---- MODULE AssertTextInFairness ----
\* The text of an Assert(FALSE, e) makes a new string, but only when the run ends. So the store can take these states.
\* count: checked at the end, with a store
EXTENDS Integers, Sequences, TLC
VARIABLES n, s
vars == <<n, s>>
Step(k) == IF k > 90 THEN Assert(FALSE, "too far: " \o ToString(k)) ELSE k + 1
Init == n = 0 /\ s = {}
Next == n < 80 /\ n' = Step(n) /\ s' = {n % 3}
Spec == Init /\ [][Next]_vars /\ WF_vars(n < 80 /\ n' = Step(n) /\ s' = {n % 3})
Prop == <>(n = 80)
====
