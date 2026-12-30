---- MODULE WarnedInAnInstanceInst ----
EXTENDS Integers
VARIABLES v, w
S(q) == v + w + q
One(i, j) == ENABLED (v' = i /\ w' = j /\ UNCHANGED <<S(1), w>>)
Two(i, j) == ENABLED (v' = i /\ w' = j /\ UNCHANGED <<v + 2 * w, v>>)
====
