---- MODULE GroupPath ----
\* EXCEPT with a path of two steps on a member of a group: the other members have no such place, and TLC doesn't look at them.
EXTENDS Naturals
CONSTANTS N, None
VARIABLES to, n
vars == <<to, n>>
P == 1..N
Init == to = [p \in P |-> IF p = 1 THEN [wait |-> FALSE, at |-> 0] ELSE None] /\ n = [p \in P |-> 0]
Send(p) == to[p] # None /\ to[p].wait = FALSE /\ to' = [to EXCEPT ![p].wait = TRUE, ![p].at = @ + 1] /\ UNCHANGED n
Get(p) == to[p] # None /\ to[p].wait /\ to[p].at < 3 /\ to' = [to EXCEPT ![p].wait = FALSE] /\ n' = [n EXCEPT ![p] = (@ + 1) % 3]
Lose(p) == to[p] # None /\ to[p].at > 1 /\ to' = [to EXCEPT ![p] = None] /\ UNCHANGED n
Join(p) == to[p] = None /\ n[p] < 2 /\ to' = [to EXCEPT ![p] = [wait |-> FALSE, at |-> 0]] /\ UNCHANGED n
Next == \E p \in P : Send(p) \/ Get(p) \/ Lose(p) \/ Join(p)
Spec == Init /\ [][Next]_vars
====
