package com.subhit.email;

import java.time.LocalDateTime;

public record EmailContent(String body, LocalDateTime receivedAt, String messageId) {
}