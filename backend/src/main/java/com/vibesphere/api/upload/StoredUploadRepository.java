package com.vibesphere.api.upload;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StoredUploadRepository extends JpaRepository<StoredUpload, String> {}
