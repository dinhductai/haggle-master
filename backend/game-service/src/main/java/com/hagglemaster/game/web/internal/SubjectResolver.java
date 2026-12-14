package com.hagglemaster.game.web.internal;

import com.hagglemaster.game.web.PlayerSubject;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;

/**
 * Finds the trusted subject of a request. M1 has only the dev header; M3 adds verification of the
 * JWT forwarded by the BFF. With no resolver every request is unauthenticated.
 */
interface SubjectResolver {

  Optional<PlayerSubject> resolve(HttpServletRequest request);
}
