package com.hagglemaster.game.web.internal;

import com.hagglemaster.game.web.PlayerSubject;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;

/**
 * Finds the trusted subject of a request: the verified JWT ({@link JwtSubjectResolver}) and, in
 * profile dev-noauth only, the dev header. The first resolver that answers wins; with no answer the
 * request is unauthenticated.
 */
interface SubjectResolver {

  Optional<PlayerSubject> resolve(HttpServletRequest request);
}
