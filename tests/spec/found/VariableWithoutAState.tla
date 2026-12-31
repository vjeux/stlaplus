---- MODULE VariableWithoutAState ----
\* A variable with two primes, which SANY doesn't see behind the operator: TLC looks for it in no state at all, and prints what Java says about that. Java's text has the name that the state has in TLC's own method.
EXTENDS Integers
VARIABLE n
Ap(F(_), x) == F(x)
More(F(_), x) == Ap(LAMBDA z : F(z) + x, x)
Kind(x) == IF x > 1 THEN 1 ELSE 0
Init == n = 0
Next == n' = n + 1 /\ (n < 2 \/ Kind(More(LAMBDA z : z', n')) = 0)
====
