---- MODULE LargeTableauError ----
\* A tableau with 162 nodes. F[n + 1] would fail where n is not in 0..2, but TLC does not evaluate it there.
EXTENDS Integers
VARIABLES n, m
vars == <<n, m>>
Init == n = 0 /\ m \in 0..1
Up == n < 4 /\ n' = n + 1 /\ m' = m
Turn == m' = 1 - m /\ n' = n
Back == n = 4 /\ n' = 0 /\ m' = m
Next == Up \/ Turn \/ Back
Spec == Init /\ [][Next]_vars /\ WF_vars(Up) /\ WF_vars(Back)
F == <<0, 1, 2>>
Turns ==
  /\ (n = 0 ~> n = 1) /\ (n = 1 ~> n = 2)
  /\ (n = 2 ~> n = 3) /\ (n = 3 ~> n = 4)
Not == ~(Turns /\ [](n \in 0..2 => F[n + 1] = n))
====
