package com.hagglemaster.game.rules;

import com.hagglemaster.game.content.Complaint;
import com.hagglemaster.game.content.GameContent;
import com.hagglemaster.game.rules.domain.Condition;
import com.hagglemaster.game.rules.domain.ConditionRegistry;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Judges complaints (docs/03-domain-rules.md section 6). Conditions are compiled once from the
 * content; evaluating a complaint is pure and needs no database.
 */
public final class RuleEngine {

  private final Map<String, Rule> rules = new LinkedHashMap<>();

  public RuleEngine(GameContent content) {
    for (Complaint complaint : content.complaints()) {
      rules.put(
          complaint.id(), new Rule(complaint, ConditionRegistry.compile(complaint.validWhen())));
    }
  }

  /** True when every condition of the complaint holds; throws for an unknown id. */
  public boolean evaluate(String complaintId, EvaluationContext context) {
    Rule rule = rules.get(complaintId);
    if (rule == null) {
      throw new IllegalArgumentException("Unknown complaint: " + complaintId);
    }
    return rule.conditions().stream().allMatch(condition -> condition.test(context));
  }

  /**
   * Complaints a player may raise about an item: those applying to it (or to every item) whose
   * required skill the player owns. Valid and invalid ones alike; choosing is the player's job.
   */
  public List<Complaint> availableFor(String itemId, Set<String> ownedSkills) {
    return rules.values().stream()
        .map(Rule::complaint)
        .filter(c -> appliesTo(c, itemId))
        .filter(c -> c.requiresSkill() == null || ownedSkills.contains(c.requiresSkill()))
        .toList();
  }

  private static boolean appliesTo(Complaint complaint, String itemId) {
    return complaint.appliesTo().contains(Complaint.ANY_ITEM)
        || complaint.appliesTo().contains(itemId);
  }

  private record Rule(Complaint complaint, List<Condition> conditions) {}
}
