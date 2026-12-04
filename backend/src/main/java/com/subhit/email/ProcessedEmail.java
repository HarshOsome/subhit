package com.subhit.email;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "processed_emails",
       uniqueConstraints = @UniqueConstraint(columnNames = { "connection_id", "gmail_message_id" }))
public class ProcessedEmail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "connection_id")
    private EmailConnection connection;

    @Column(name = "gmail_message_id")
    private String gmailMessageId;

    private LocalDateTime processedAt;

    public ProcessedEmail() {
    }

    public ProcessedEmail(EmailConnection connection, String gmailMessageId) {
        this.connection = connection;
        this.gmailMessageId = gmailMessageId;
        this.processedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public EmailConnection getConnection() { return connection; }
    public String getGmailMessageId() { return gmailMessageId; }
    public LocalDateTime getProcessedAt() { return processedAt; }
}