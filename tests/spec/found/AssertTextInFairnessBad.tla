---- MODULE AssertTextInFairnessBad ----
\* As above, but the fairness comes to the Assert.
EXTENDS Integers, Sequences, TLC
VARIABLES n, s
vars == <<n, s>>
Step(k) == IF k > 60 THEN Assert(FALSE, "too far: " \o ToString(k)) ELSE k + 1
Init == n = 0 /\ s = {}
Next == n < 80 /\ n' = n + 1 /\ s' = {n % 7, n % 5}
Spec == Init /\ [][Next]_vars /\ WF_n(n < 80 /\ n' = Step(n))
Prop == <>(n = 80)
====
