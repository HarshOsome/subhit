package com.subhit.email;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProcessedEmailRepository extends JpaRepository<ProcessedEmail, Long> {

    @Query("select p.gmailMessageId from ProcessedEmail p where p.connection = :connection")
    List<String> findMessageIdsByConnection(@Param("connection") EmailConnection connection);

    void deleteByConnection(EmailConnection connection);
}