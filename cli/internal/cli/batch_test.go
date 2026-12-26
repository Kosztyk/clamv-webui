package cli

import (
	"context"
	"encoding/json"
	"io"
	"net/http"
	"os"
	"path/filepath"
	"slices"
	"strings"
	"testing"
)

func TestBatchWaitPreservesAcceptedIDsAndKnownDetections(t *testing.T) {
	for _, tc := range []struct {
		name         string
		json, cancel bool
		code         int
	}{{"json", true, false, 1}, {"table", false, false, 1}, {"cancel", true, true, 130}} {
		t.Run(tc.name, func(t *testing.T) {
			ctx, cancel := context.WithCancel(context.Background())
			defer cancel()
			ids := []string{"first-id", "second-id", "third-id"}
			h := testCLI(t, func(w http.ResponseWriter, r *http.Request) {
				switch r.URL.Path {
				case "/api/v1/scans/uploads":
					_, _ = io.Copy(io.Discard, r.Body)
					w.WriteHeader(http.StatusAccepted)
					writeJSON(w, submitted{Created: 3, JobIDs: ids})
				case "/api/v1/jobs/first-id/progress":
					writeJSON(w, progress{JobID: ids[0], Status: "FINISHED", Completed: true, Verdict: "VIRUS_FOUND"})
				case "/api/v1/jobs/first-id":
					writeJSON(w, job{ID: ids[0], Status: "FINISHED", Verdict: "VIRUS_FOUND", Signatures: []string{"test-signature"}})
				case "/api/v1/jobs/second-id/progress":
					if tc.cancel {
						cancel()
						<-r.Context().Done()
						return
					}
					w.WriteHeader(http.StatusServiceUnavailable)
				default:
					t.Errorf("unexpected route %s", r.URL.Path)
				}
			})
			args := []string{"scan", "upload", "--wait"}
			if tc.json {
				args = append(args, "--json")
			}
			dir := t.TempDir()
			for _, id := range ids {
				path := filepath.Join(dir, id+".txt")
				if err := os.WriteFile(path, []byte("synthetic"), 0600); err != nil {
					t.Fatal(err)
				}
				args = append(args, path)
			}
			got := h.input(ctx, "", args...)
			check(t, got, tc.code, ids[0], ids[1], ids[2], "VIRUS_FOUND", "test-signature")
			if !strings.Contains(got.stderr, ids[1]) {
				t.Fatal("missing failed job in diagnostic")
			}
			if !tc.json {
				if strings.Count(got.out, "UNRESOLVED") != 2 {
					t.Fatal(got.out)
				}
				return
			}
			var result struct {
				All     []string `json:"jobIds"`
				Pending []string `json:"unresolvedJobIds"`
				Jobs    []job    `json:"jobs"`
			}
			if err := json.Unmarshal([]byte(got.out), &result); err != nil {
				t.Fatal(err)
			}
			if !slices.Equal(result.All, ids) || !slices.Equal(result.Pending, ids[1:]) || len(result.Jobs) != 1 || result.Jobs[0].ID != ids[0] {
				t.Fatalf("bad partial response %s", got.out)
			}
		})
	}
}
