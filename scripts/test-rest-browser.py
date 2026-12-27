#!/usr/bin/env python3
"""Chromium tests for REST job ordering, nested results and tab navigation, without external services."""
import json
import os
from pathlib import Path
from playwright.sync_api import expect, sync_playwright

JS = Path(__file__).resolve().parents[1] / "src/main/resources/static/js"
FIXTURE = """
<!doctype html><html lang="en"><body>
<div class="tabs"><a class="tab-link" href="/dashboard">Dashboard</a>
<a class="tab-link" href="/jobs">Jobs</a></div>
<main class="app-main">
<section data-rest-jobs data-page-size="25">
<form data-rest-filters><input name="request_id"><button>Filter</button></form>
<div data-rest-jobs-message></div><div data-rest-job-table></div><div data-rest-detail hidden></div>
<button data-rest-export="csv">CSV</button><button data-rest-export="json">JSON</button>
<button data-rest-analyze>Analyze</button><div data-rest-report-status></div><div data-rest-analytics></div></section>
<form data-rest-upload><input type="file" name="files"><button type="submit">Upload</button></form>
<div data-rest-upload-status></div>
</main></body></html>
"""
# Hold selected responses until the test releases them. No network or timing races.
MOCK = """() => {
  window.calls = [];
  window.responses = {};
  window.fetch = url => {
    calls.push(url);
    return new Promise(resolve => responses[url] = value => {
      delete responses[url];
      if(url.includes('format=csv')) {
        resolve(new Response(value, {headers: {'Content-Type':'text/csv;charset=UTF-8',
          'X-Report-Included-Jobs':'2','X-Report-Matching-Retained-Jobs':'3','X-Report-Truncated':'true'}}));
      } else resolve({ok:true, text:async()=>value, json:async()=>value});
    });
  };
}"""


def reply(page, path, value):
    page.wait_for_function("key => typeof responses[key] === 'function'", arg=path)
    page.evaluate("([key,value]) => responses[key](value)", [path, value])


def main():
    with sync_playwright() as runtime:
        browser = runtime.chromium.launch(executable_path=os.environ.get("CHROMIUM_PATH"))
        page = browser.new_page()
        page.set_default_timeout(12000)
        errors = []
        page.on("pageerror", lambda error: errors.append(str(error)))
        page.route("**/*", lambda route: route.fulfill(body=FIXTURE, content_type="text/html"))
        page.goto("https://example.test/api-reports")
        page.evaluate(MOCK)
        for script in ("tabs-pjax.js", "rest-api.js"):
            page.add_script_tag(path=str(JS / script))
        page.evaluate("document.dispatchEvent(new Event('clamav:page-ready'))")
        page.locator("input[name=request_id]").fill("current")
        page.get_by_text("Filter", exact=True).click()
        reply(page, "/rest-monitor/jobs?page=1&page_size=25", {"jobs": [{"id": "stale"}]})
        reply(page, "/rest-monitor/jobs?request_id=current&page=1&page_size=25",
              {"limited": True, "upstream_total": 105, "upstream_returned": 25,
               "jobs": [{"id": "one"}, {"id": "two", "progress": {"completed_files": 0, "total_files": 2}},
                        {"id": "conflict", "status": "completed", "verdict": "clean", "files": [{"status": "infected"}]},
                        {"id": "partial", "status": "failed", "monitorOutcome": {"kind":"FAILED", "detected": True, "finished": True}}]})
        table = page.locator("[data-rest-job-table]")
        expect(table).to_contain_text("0/2")
        expect(table).not_to_contain_text("stale")
        expect(page.locator("[data-rest-jobs-message]")).to_contain_text("Partial results")
        expect(page.locator("[data-rest-jobs-message]")).to_contain_text("25 of 105 upstream jobs before filtering")
        for job in ("conflict", "partial"):
            row = table.locator("tbody tr").filter(has_text=job)
            expect(row.locator("td").nth(3)).to_have_text("infected")
        for key in ("one", "two"):
            table.get_by_text(key, exact=True).click()
        reply(page, "/rest-monitor/jobs/two", {"id": "two", "status": "completed", "verdict": "clean", "files": [
            {"name": "sample", "result": {"isInfected": True, "viruses": ["Signature.One", "Signature.Two"]}}]})
        reply(page, "/rest-monitor/jobs/one", {"id": "one", "status": "running"})
        detail = page.locator("[data-rest-detail]")
        expect(detail).to_contain_text("Job two")
        expect(detail).to_contain_text("Verdict: infected")
        expect(detail).not_to_contain_text("Verdict: clean")
        expect(detail).to_contain_text("Signature.One, Signature.Two")
        expect(detail).not_to_contain_text("[object Object]")
        page.get_by_text("Analyze", exact=True).click()
        # Changing a filter invalidates a report in progress.
        page.locator("input[name=request_id]").fill("next")
        page.get_by_text("Filter", exact=True).click()
        reply(page, "/rest-monitor/export?request_id=current&detail=files&format=json", {"included_jobs": 99, "clean_jobs": 99})
        reply(page, "/rest-monitor/jobs?request_id=next&page=1&page_size=25", {"jobs": []})
        expect(page.locator("[data-rest-analytics]")).to_be_empty()
        # Unapplied changes must not affect a report or the next poll.
        page.locator("input[name=request_id]").fill("not-applied")
        page.get_by_text("Analyze", exact=True).click()
        reply(page, "/rest-monitor/export?request_id=next&detail=files&format=json",
              {"included_jobs": 2, "matching_retained_jobs": 3, "truncated": True,
               "clean_jobs": 0, "unknown_jobs": 2, "daily": [{"date": "2026-03-01", "total": 2}],
               "threats": [{"signature": "<b>Signature</b>", "files": 1}]})
        analytics = page.locator("[data-rest-analytics]")
        expect(analytics).to_contain_text("Unknown2")
        expect(analytics).to_contain_text("2026-03-01 UTC")
        expect(analytics).to_contain_text("<b>Signature</b>")
        expect(analytics.locator("b")).to_have_count(0)
        expect(page.locator("[data-rest-report-status]")).to_contain_text("2 of 3 jobs · Partial report")
        print("PASS filters, selection order, zero progress, nested signatures and unknown verdicts")

        for label, path, body in (
            ("CSV", "/rest-monitor/export?request_id=next&detail=files&format=csv", 'job,signature\r\n1,Test.Signature\r\n'),
            ("JSON", "/rest-monitor/export?request_id=next&detail=files&format=json",
             {"included_jobs": 2, "matching_retained_jobs": 3, "truncated": True, "jobs": []}),
        ):
            with page.expect_download() as downloaded:
                page.get_by_text(label, exact=True).click()
                reply(page, path, body)
            assert downloaded.value.suggested_filename == "clamav-api-report." + label.lower()
            payload = downloaded.value.path().read_bytes().decode("utf-8")
            assert (json.loads(payload) if label == "JSON" else payload) == body
            expect(page.locator("[data-rest-report-status]")).to_contain_text("Exported 2 of 3 jobs · Partial report")
        print("PASS CSV and JSON report downloads preserve applied filters and partial coverage")

        # Webhook discovery is still pending when the first upload is sent.
        for key in ("first", "second"):
            page.locator("input[type=file]").set_input_files(
                {"name": key+".txt", "mimeType": "text/plain", "buffer": b"test"})
            page.get_by_text("Upload", exact=True).click()
            reply(page, "/rest-monitor/upload", {"job_id": key})
            page.wait_for_function("id => !!responses['/rest-monitor/jobs/'+id]", arg=key)
        reply(page, "/rest-monitor/jobs/second", {"id": "second", "status": "completed", "verdict": "infected"})
        reply(page, "/rest-monitor/jobs/first", {"id": "first", "status": "completed", "verdict": "clean"})
        expect(page.locator("[data-rest-upload-status]")).to_contain_text("infected")
        expect(page.locator(".rest-upload-outcome")).to_contain_text("Job second")
        print("PASS upload before webhook discovery and reversed polling responses")

        for key, record, expected in (
            ("timeout", {"status": "timeout"}, "failed"),
            ("positive", {"status": "infected"}, "infected"),
            ("nested", {"status": "completed", "result": {"verdict": "infected"}}, "infected"),
            ("server", {"status": "completed", "verdict": "clean",
                        "monitorOutcome": {"kind": "INFECTED", "detected": True, "finished": True}}, "infected"),
        ):
            page.locator("input[type=file]").set_input_files(
                {"name": key+".txt", "mimeType": "text/plain", "buffer": b"test"})
            page.get_by_text("Upload", exact=True).click()
            reply(page, "/rest-monitor/upload", {"job_id": key})
            reply(page, "/rest-monitor/jobs/"+key, {"id":key, **record})
            expect(page.locator("[data-rest-upload-status]")).to_have_text(
                "Scan finished · " + record["status"] + " · " + expected)
        print("PASS conflicting outcomes, partial coverage and terminal REST polling")

        # Mock fetch intentionally ignores abort to exercise stale response handling.
        for name in ("Dashboard", "Jobs"):
            page.get_by_text(name, exact=True).click()
        reply(page, "/jobs", '<main class="app-main">Newest view</main>')
        reply(page, "/dashboard", '<main class="app-main">Stale view</main>')
        expect(page.locator("main")).to_have_text("Newest view")
        expect(page).to_have_url("https://example.test/jobs")
        assert not errors, errors
        print("PASS only the last tab can change the page and history")
        browser.close()


if __name__ == "__main__":
    main()
