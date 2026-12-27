---- MODULE GroupPathFails ----
\* The same, but one member does it without a look: TLC fails for that one, in its action.
EXTENDS Naturals
CONSTANTS N, None
VARIABLES to, n
vars == <<to, n>>
P == 1..N
Init == to = [p \in P |-> IF p = 3 THEN None ELSE [wait |-> FALSE, at |-> 0]] /\ n = 0
Send(p) == n = 4 * p /\ to' = [to EXCEPT ![p].wait = ~@, ![p].at = @ + 1] /\ n' = n + 1
Step(p) == n < 4 * p /\ n' = n + 1 /\ UNCHANGED to
Next == \E p \in P : Send(p) \/ Step(p)
Spec == Init /\ [][Next]_vars
====
