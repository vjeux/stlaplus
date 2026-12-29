---- MODULE UnchangedInst ----
EXTENDS Integers
VARIABLES v, w
S(n) == v + n
E(n) == ENABLED (v' = 2 /\ w' = 5 /\ UNCHANGED S(n))
G(n) == ENABLED (v' = 7 /\ w' = 2 /\ UNCHANGED S(n))
====
