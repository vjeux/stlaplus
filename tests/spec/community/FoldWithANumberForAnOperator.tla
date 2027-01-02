---- MODULE FoldWithANumberForAnOperator ----
\* An operator whose whole text is a number is that number for TLC, and Java can't hand it to FoldSet: it fails before the call, also if the set is empty and nobody would ever use the operator.
EXTENDS Naturals, FiniteSetsExt
VARIABLES n, s, out
Init == n = 0 /\ s = {1} /\ out = 0
Next == n < 600 /\ n' = n + 1 /\ s' = {} /\ out' = IF n < 500 THEN 0 ELSE FoldSet(LAMBDA a, b : 1, 0, s)
====
