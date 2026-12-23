/* End-to-end test with the packaged Web UI, real REST jobs and a simulated ClamAV engine.
 * Build with mvn package. Set REST_API_SOURCE to the job-enabled REST source with
 * its npm dependencies installed. Install jsdom 26 in a temporary tool directory.
 * Run with NODE_PATH=<tool-directory>/node_modules node scripts/test-rest-integration.cjs.
 */
'use strict';

const fs = require('node:fs');
const os = require('node:os');
const net = require('node:net');
const path = require('node:path');
const assert = require('node:assert/strict');
const {randomBytes} = require('node:crypto');
const {spawn, execFileSync} = require('node:child_process');
const {JSDOM, CookieJar, VirtualConsole} = require('jsdom');

const root = path.resolve(__dirname, '..');
if (!process.env.REST_API_SOURCE) throw new Error('Set REST_API_SOURCE to the custom REST API source directory');
const apiSource = path.resolve(process.env.REST_API_SOURCE);
const version = execFileSync('python3', [path.join(root, 'scripts/check-versions.py'), '--print-version'], {encoding:'utf8'}).trim();
const jarPath = path.join(root, 'target', 'clamav-web-client-' + version + '.jar');
if (!fs.existsSync(jarPath)) throw new Error('Build the application with mvn package first');
const temp = fs.mkdtempSync(path.join(os.tmpdir(), 'clamav-gui-e2e-'));
const key = randomBytes(32).toString('hex');
const password = randomBytes(24).toString('hex');
const children = [];
let dom, checks = 0;

function check(name, value) {
  assert.ok(value, name);
  checks++;
  console.log('PASS ' + name);
}

function child(name, cmd, args, settings) {
  // Isolate admin credentials, data and job delivery from any deployment environment.
  const env = {HOME:temp, ...settings};
  for (const variable of ['PATH', 'JAVA_HOME', 'JAVA_TOOL_OPTIONS', 'NODE_PATH', 'SystemRoot', 'LANG', 'TMPDIR', 'TEMP', 'TMP']) {
    if (process.env[variable]) env[variable] = process.env[variable];
  }
  const proc = spawn(cmd, args, {cwd:temp, env, stdio:'ignore'});
  children.push({name, proc});
  proc.once('error', () => { proc.failed = true; });
}

async function stop({proc}) {
  if (!proc.pid || proc.exitCode !== null || proc.signalCode !== null) return;
  await new Promise(resolve => {
    const timeout = setTimeout(() => proc.kill('SIGKILL'), 10000);
    proc.once('close', () => { clearTimeout(timeout); resolve(); });
    proc.kill('SIGTERM');
  });
}

async function wait(fn, message, timeout = 30000) {
  const end = Date.now() + timeout;
  while (Date.now() < end) {
    for (const {name, proc} of children) {
      if (proc.failed || proc.exitCode !== null || proc.signalCode !== null) {
        throw new Error(name + ' stopped before completing ' + message);
      }
    }
    const value = await fn();
    if (value) return value;
    await new Promise(resolve => setTimeout(resolve, 100));
  }
  throw new Error('Timed out waiting for ' + message);
}

function loopbackPort() {
  return new Promise((resolve, reject) => {
    const server = net.createServer();
    server.once('error', reject);
    server.listen(0, '127.0.0.1', () => {
      const port = server.address().port;
      server.close(() => resolve(port));
    });
  });
}

async function ready(url, headers = {}) {
  try {
    const response = await fetch(url, {headers, redirect:'error', signal:AbortSignal.timeout(3000)});
    await response.body?.cancel();
    return response.ok;
  } catch {
    return false;
  }
}

async function test() {
  const apiPort = await loopbackPort();
  const api = 'http://127.0.0.1:' + apiPort;
  child('REST API', process.execPath, ['-e', `
    const {createRequire} = require('node:module');
    const fs = require('node:fs/promises');
    const req = createRequire(process.env.REST_API_SOURCE + '/package.json');
    const clam = req.resolve('clamscan');
    class FakeEngine {
      async init() { return this; }
      async getVersion() { return 'ClamAV test/1/Mon Sep 28 2026'; }
      async scanFile(file) {
        const payload = await fs.readFile(file);
        await new Promise(resolve => setTimeout(resolve, 150));
        if (payload.includes('SIMULATE-FAIL')) throw new Error('Simulated scan failure');
        const isInfected = payload.includes('SIMULATE-INFECTED');
        return {isInfected, viruses:isInfected ? ['Test.Signature'] : []};
      }
    }
    require.cache[clam] = {id:clam, filename:clam, loaded:true, exports:FakeEngine};
    req('./src/server').makeServer(req('./src/config')).then(server => {
      process.once('SIGTERM', async () => {
        server.close();
        await server.jobs.stop();
        process.exit();
      });
    });
  `], {
    REST_API_SOURCE:apiSource, APP_HOST:'127.0.0.1', APP_PORT:String(apiPort), APP_API_KEY:key,
    APP_FORM_KEY:'FILES', APP_DATA_DIR:path.join(temp, 'api-state'), APP_TEMP_FILE_DIR:path.join(temp, 'api-uploads'),
    APP_MAX_CONCURRENT_SCANS:'1', NODE_ENV:'test'
  });
  await wait(() => ready(api + '/api/v1/stats', {'X-API-Key':key}), 'REST API startup');
  const unauthenticated = await fetch(api + '/api/v1/stats');
  check('External REST service requires its own API key', unauthenticated.status === 401);

  const guiPort = await loopbackPort();
  const base = 'http://127.0.0.1:' + guiPort;
  child('Web UI', 'java', [
    '-jar', jarPath, '--server.address=127.0.0.1', '--server.port=' + guiPort,
    // This isolated loopback fixture uses plain HTTP. Honor normal cookie-jar rules.
    '--server.servlet.session.cookie.secure=false',
    '--spring.datasource.url=jdbc:h2:mem:e2e;MODE=PostgreSQL;DB_CLOSE_DELAY=-1'
  ], {
    CLAMAV_BOOTSTRAP_ADMIN_PASSWORD:password, CLAMAV_HOST:'127.0.0.1',
    CLAMAV_REST_URL:api, CLAMAV_REST_API_KEY:key, CLAMAV_REST_TIMEOUT_SECONDS:'5'
  });
  await wait(() => ready(base + '/login'), 'GUI startup', 120000);

  const cookies = new CookieJar();
  async function gui(route, opts = {}) {
    const url = new URL(route, base);
    assert.equal(url.origin, base, 'GUI requests must be same-origin');
    const headers = new Headers(opts.headers);
    headers.set('Cookie', cookies.getCookieStringSync(url.href));
    const response = await fetch(url, {...opts, headers, redirect:'manual', signal:opts.signal || AbortSignal.timeout(15000)});
    for (const cookie of response.headers.getSetCookie()) cookies.setCookieSync(cookie, url.href);
    return response;
  }

  const login = JSDOM.fragment(await (await gui('/login')).text());
  const csrf = login.querySelector('form[action="/login"] input[name="_csrf"]')?.value;
  assert.ok(csrf, 'login CSRF token');
  assert.ok(cookies.getCookieStringSync(base).includes('JSESSIONID='), 'login session cookie');
  const signed = await gui('/login', {
    method:'POST', body:new URLSearchParams({username:'admin', password, _csrf:csrf})
  });
  check('Authenticated GUI login', signed.status === 302 && signed.headers.get('location')?.endsWith('/dashboard'));
  const page = await gui('/api-reports');
  const html = await page.text();
  check('Reports page rendered', page.ok && html.includes('data-rest-jobs') && html.includes('data-rest-filters'));
  check('API key absent from browser HTML', !html.includes(key));
  const markup = JSDOM.fragment(html);
  const uiCsrf = markup.querySelector('meta[name="_csrf"]')?.content;
  const csrfHeader = markup.querySelector('meta[name="_csrf_header"]')?.content;
  assert.ok(uiCsrf && csrfHeader, 'page CSRF token and header');

  const form = new FormData();
  form.append('files', new Blob(['clean file']), 'normal.txt');
  form.append('files', new Blob(['SIMULATE-INFECTED']), '=malicious.txt');
  const submitted = await gui('/rest-monitor/upload', {method:'POST', headers:{[csrfHeader]:uiCsrf}, body:form});
  assert.equal(submitted.status, 202, 'GUI multipart upload');
  const {job_id:id} = await submitted.json();
  check('GUI streams multipart to actual asyncscan endpoint', id);
  const jobPath = '/rest-monitor/jobs/' + encodeURIComponent(id);
  const complete = await wait(async () => {
    const response = await gui(jobPath);
    assert.equal(response.status, 200, 'job details');
    const job = await response.json();
    assert.notEqual(job.status, 'failed', 'REST job failed');
    return job.status === 'completed' && job;
  }, 'API job completion');
  check('Per-file detection and completed progress',
    complete.verdict === 'infected' && complete.progress.completed_files === 2 &&
    complete.files[0].status === 'clean' && complete.files[1].result.viruses[0] === 'Test.Signature');
  const denied = await gui(jobPath + '/webhook/retry', {method:'POST'});
  check('Mutations without CSRF rejected', denied.status === 403);

  // Execute the actual browser bundle served by this JAR. Keep all REST calls live.
  const script = await gui('/js/rest-api.js');
  assert.equal(script.status, 200, 'REST UI JavaScript');
  const source = await script.text();
  const errors = [];
  const virtualConsole = new VirtualConsole();
  virtualConsole.on('jsdomError', error => errors.push(error));
  dom = new JSDOM(html, {
    url:base + '/api-reports', runScripts:'outside-only', pretendToBeVisual:true, cookieJar:cookies, virtualConsole
  });
  const w = dom.window;
  const doc = w.document;
  const select = selector => doc.querySelector(selector);
  w.fetch = gui;
  w.AbortController = AbortController;
  w.addEventListener('error', event => errors.push(event.message));
  w.eval(source);
  const metric = (selector, label) => Array.from(doc.querySelectorAll(selector + ' .metric'))
    .find(card => card.querySelector('span')?.textContent === label)?.querySelector('strong')?.textContent;
  await wait(() => select('.rest-job-link')?.textContent === id && metric('[data-rest-metrics]', 'Files scanned') === '2', 'DOM job list and totals');
  check('Live UI renders API totals and jobs', metric('[data-rest-metrics]', 'Detections') === '1');
  select('.rest-job-link').click();
  await wait(() => select('[data-rest-detail]').textContent.includes('Test.Signature'), 'DOM job detail');
  check('Job detail interaction renders file verdicts', !select('[data-rest-detail]').hidden && select('[data-rest-detail]').textContent.includes('normal.txt'));
  const filters = select('[data-rest-filters]');
  filters.elements.namedItem('infected').value = 'false';
  filters.dispatchEvent(new w.Event('submit', {bubbles:true, cancelable:true}));
  await wait(() => select('[data-rest-jobs-message]').textContent.includes('No matching API jobs'), 'DOM filter');
  check('UI filters reach real API', !select('.rest-job-link'));

  const main = select('main.app-main');
  const fresh = await gui('/api-reports', {headers:{'X-Requested-With':'PJAX', Accept:'text/html'}});
  assert.ok(fresh.ok, 'PJAX response');
  main.innerHTML = new w.DOMParser().parseFromString(await fresh.text(), 'text/html').querySelector('main.app-main').innerHTML;
  doc.dispatchEvent(new w.Event('clamav:page-ready'));
  await wait(() => select('.rest-job-link')?.textContent === id, 'PJAX reinitialization');
  check('Live polling reinitializes after tab navigation', !filters.isConnected && select('[data-rest-filters]').elements.namedItem('infected').value === '');

  const response = await gui('/rest-monitor/export?detail=files&format=json');
  assert.equal(response.status, 200, 'report endpoint');
  const report = await response.json();
  check('Report aggregates real API history', report.included_jobs === 1 && report.infected_files === 1 && report.files_scanned === 2 && report.truncated === false);
  const csv = await gui('/rest-monitor/export?detail=files&format=csv');
  const csvText = await csv.text();
  check('CSV exports detections and neutralizes formulas', csv.ok && csvText.includes('Test.Signature') && csvText.includes("'=malicious.txt"));
  select('[data-rest-analyze]').click();
  await wait(() => metric('[data-rest-analytics]', 'Test.Signature') === '1', 'DOM analytics');
  const day = new Date(complete.created_at).toISOString().slice(0, 10);
  check('Analytics interaction renders daily totals and signatures', metric('[data-rest-analytics]', day + ' UTC') === '1');
  check('No frontend JavaScript errors', errors.length === 0);
  const audit = await gui('/admin/audit');
  const auditHtml = await audit.text();
  check('GUI audit includes API submission and export', audit.ok && auditHtml.includes('SCAN_REST_UPLOAD') && auditHtml.includes('REST_REPORT_EXPORT'));
  console.log(JSON.stringify({checks}));
}

test().catch(error => {
  console.error(error.message);
  process.exitCode = 1;
}).finally(async () => {
  dom?.window.close();
  await Promise.all(children.map(stop));
  fs.rmSync(temp, {recursive:true, force:true});
});
