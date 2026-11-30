package org.example.littleagent.runtime.session;

import java.util.Optional;

/**
 * Session checkpoint 的存储接口。
 */
public interface SessionStore {

    void save(SessionCheckpoint checkpoint);

    Optional<SessionCheckpoint> findBySessionId(String sessionId);
}
