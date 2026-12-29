package com.khatalens.document;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ReceiptRepository extends JpaRepository<Receipt, UUID> {
    List<Receipt> findByWorkspaceIdOrderByCreatedAtDesc(String workspaceId);
    Optional<Receipt> findByWorkspaceIdAndChecksum(String workspaceId, String checksum);
}
