---- MODULE AssertInTheSecondState ----
\* An assertion in the second state, beside a violated invariant in another one.
EXTENDS Integers, TLC
VARIABLES n, k
Init == n = 0 /\ k \in 1..3
Next == n < 40 /\ n' = n + 1 /\ k' = k /\ (n = 1 /\ k = 2 => Assert(FALSE, "wrong"))
Inv == ~(n = 1 /\ k = 3)
====
