package info.trizub.clamav.webclient.repo;

import info.trizub.clamav.webclient.model.QuarantineArtifact;
import info.trizub.clamav.webclient.model.ScanJobStatus;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuarantineArtifactRepository extends JpaRepository<QuarantineArtifact, String> {
  List<QuarantineArtifact> findByJobIdOrderByIdAsc(String jobId);

  // Retention only needs IDs and destination paths. A single directory scan may
  // have many artifacts, so bound the result independently of the job page.
  record Destination(String id, String jobId, String destinationPath) {}

  @Query(
      "select a.id, a.jobId, a.destinationPath from QuarantineArtifact a "
          + "where a.jobId in :jobs and a.id > :after order by a.id")
  List<Destination> retentionDestinations(
      @Param("jobs") List<String> jobs, @Param("after") String after, Pageable page);

  /** Keyset traversal also repairs finished jobs whose permission hardening was interrupted. */
  @Query(
      "select a from QuarantineArtifact a where a.id > :lastId and a.status in "
          + "('PREPARED', 'HARDEN_FAILED') order by a.id")
  List<QuarantineArtifact> findOutstandingAfter(@Param("lastId") String lastId, Pageable page);

  /** Only unfinished jobs are checked on startup; avoid materializing all historical artifacts. */
  @Query(
      "select distinct a.jobId from QuarantineArtifact a where a.jobId in "
          + "(select j.id from ScanJob j where j.status = :status) order by a.jobId")
  List<String> findRecoverableJobIds(@Param("status") ScanJobStatus status, Pageable page);
}
