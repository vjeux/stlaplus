---- MODULE GroupTrace ----
\* Which member of a group made a step: its name, its place and its arguments stand in the trace.
EXTENDS Naturals, Sequences
CONSTANT N
VARIABLES x, last
vars == <<x, last>>
P == 1..N
Init == x = [p \in P |-> 0] /\ last = 0
Up(p, q) == x[p] < 2 /\ x[q] = 0 /\ x' = [x EXCEPT ![p] = @ + 1] /\ last' = p * 10 + q
Down(p) == x[p] = 2 /\ x' = [x EXCEPT ![p] = 0] /\ last' = p
Next == \E p \in P : (\E q \in P : Up(p, q)) \/ Down(p)
Spec == Init /\ [][Next]_vars
Never == ~(last = 4 /\ x[2] = 1 /\ x[N] = 1)
====
