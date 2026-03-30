package com.hometax.hometax_be.repository;

import com.hometax.hometax_be.domain.entity.Notice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NoticeRepository extends JpaRepository<Notice, Long> {
    Page<Notice> findAllByBadge(String badge, Pageable pageable);
    List<Notice> findAllByOrderByPublishedAtDesc(Pageable pageable);
}
