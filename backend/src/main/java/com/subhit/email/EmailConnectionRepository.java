package com.subhit.email;

import org.springframework.data.jpa.repository.JpaRepository;
import com.subhit.user.User;
import java.util.List;

public interface EmailConnectionRepository extends JpaRepository<EmailConnection, Long> {
    List<EmailConnection> findByUser(User user);
}