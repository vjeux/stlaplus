---- MODULE WrittenFilterInAState ----
\* TLC lists [{1} -> F] for the fingerprint of a state, but keeps F as it was written, and asks it again for the next such set. The code took two of these sets for the same value because they were made of the same F, so there were fewer states than in TLC. If a function or a filter has a body that somebody notices, TLC does everything.
EXTENDS Integers, TLC
VARIABLES n, x
F == {s \in SUBSET (1..3) : RandomElement(1..5) > 2}
Init == n = 0 /\ x = {}
Next == n' = (n + 1) % 700 /\ x' = IF n = 0 THEN [{1} -> F] ELSE x
Spec == Init /\ [][Next]_<<n, x>> /\ WF_n(Next)
Pr == []<>(n = 5)
====
