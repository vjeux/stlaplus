---- MODULE FairnessOfTheNextStateByTheConfiguration ----
\* The next-state action itself takes a value from a set that the configuration makes one with a prime, and there is a fairness condition with this action. Whoever keeps the set for a state misses next states, and with them the violated invariant.
EXTENDS Naturals
VARIABLES x, y, out
Choice == {y}
Really == {y', 5}
Init == x = 0 /\ y = 0 /\ out = 0
Next == x' = (IF x < 500 THEN x + 1 ELSE 0) /\ y' \in 0..1 /\ out' \in Choice
Spec == Init /\ [][Next]_<<x, y, out>> /\ WF_<<x, y, out>>(Next)
Goal == []<>(x = 7)
Inv == out # 1 \/ x < 400
====
