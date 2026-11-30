package com.example.youtubetrend.collection.repository;

import com.example.youtubetrend.collection.model.CollectionRun;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface CollectionRunRepository extends JpaRepository<CollectionRun, UUID> {}
