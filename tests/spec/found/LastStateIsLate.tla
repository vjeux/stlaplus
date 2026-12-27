---- MODULE LastStateIsLate ----
\* The invariant is violated in state 12, where the behavior also gets to a point from which on nothing can repair the temporal property: TLC makes the next states of this state again then.
EXTENDS Naturals, Sequences
VARIABLES n, q
Init == n = 0 /\ q = <<1>>
Next == n < 40 /\ n' = n + 1 /\ q' = <<n>>
Spec == Init /\ [][Next]_<<n, q>>
Inv == n < 11
Live == [](n < 11)
Live2 == [](n # 11 \/ n > 20)
====
