---- MODULE RecursiveArgumentPrimedInside ----
\* The LET of a RECURSIVE operator has a RECURSIVE definition itself, and that one primes the argument of the outer one. SANY only notices when the levels of this module are checked once more, which TLC never does: `Levels.java` with -Dask=again.
EXTENDS Naturals
VARIABLE x
RECURSIVE F(_)
F(p) == [(LET RECURSIVE L L == ENABLED ((p)') IN 2) EXCEPT ![1] = @ + 1]
RECURSIVE G(_)
G(p) == IF p = 0 THEN 0 ELSE (LET RECURSIVE L L == ENABLED (x' = p') IN p + G(p - 1))
Init == x = 0
Next == x < 3 /\ x' = x + 1
Small == G(x) < 6
====
