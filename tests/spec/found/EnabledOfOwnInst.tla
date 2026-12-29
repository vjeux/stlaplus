---- MODULE EnabledOfOwnInst ----
EXTENDS Integers
VARIABLES v, w
vars == <<v, w>>
A(i, j) == v' = i /\ w' = j
B(i) == \/ v' \in {i, 7} /\ UNCHANGED w
        \/ w > i /\ UNCHANGED vars
C(i, j) == ENABLED (A(i, j) /\ UNCHANGED v)
D(i, j) == ENABLED (A(i, j) /\ UNCHANGED vars)
E(i) == ENABLED (IF v = i THEN v' = w ELSE v' = i /\ w' \in 0..v /\ w' = w)
G(i) == ENABLED (\E k \in {i, v} : v' = k /\ (k > 2 => UNCHANGED <<v, w>>))
H(i, j) == ENABLED [A(i, j) /\ v' = w]_vars
K(i, j) == ENABLED <<A(i, j)>>_vars
L(i) == ENABLED <<B(i)>>_<<v>>
====
