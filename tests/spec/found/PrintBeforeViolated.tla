---- MODULE PrintBeforeViolated ----
\* TLC does Up itself, because it prints, and for n = 4 its step is too long. That depends on the state before. TLC does every second state completely here, and the state in front of the one with n = 4 has n = 203: for that one the step would be all right.
\* compiler: -Dstla.compile.after=3 -Dstla.compile.every=2
EXTENDS Integers, TLC
VARIABLES n, m
vars == <<n, m>>
Init == n \in {0, 100, 200} /\ m = 0
Up == PrintT(<<"up", n>>) /\ n % 100 < 20 /\ n' = n + (IF n % 100 = 4 THEN 2 ELSE 1) /\ m' = m
Back == n % 100 = 9 /\ n' = n - 9 /\ m' = m
Next == Up \/ Back
Step == [][n' <= n + 1]_vars
====
