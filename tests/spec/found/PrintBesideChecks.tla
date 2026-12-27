---- MODULE PrintBesideChecks ----
\* TLC does Up itself, because it prints, and the code says whether the invariant and the step property hold for its next states. Where they print, TLC evaluates them, too.
EXTENDS Integers, TLC
VARIABLES n, m
vars == <<n, m>>
Init == n = 0 /\ m = 0
Up == n < 5 /\ PrintT(<<"up", n>>) /\ n' = n + 1 /\ m' \in {m, (m + 1) % 3}
Down == n = 5 /\ n' = 0 /\ m' = m
Next == Up \/ Down
Inv == n < 3 \/ PrintT(<<"inv", n, m>>)
Step == [][n' # 2 \/ m' = m \/ PrintT(<<"step", n, m>>)]_vars
====
