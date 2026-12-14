package com.hagglemaster.game.rules.domain;

import com.hagglemaster.game.rules.EvaluationContext;

/** One condition of a complaint's {@code validWhen}; a complaint is valid when all hold. */
public interface Condition {

  boolean test(EvaluationContext context);
}
