---- MODULE TypedDomain ----
\* A function with arguments without a type and of type A: f[B_1] fails when TLC compares B_1 with A_1, and f[m] is found before that.
EXTENDS Integers, FiniteSets
CONSTANTS m, A_1, A_2, B_1
VARIABLES n, f
Init == n = 0 /\ f = [i \in {m, A_1, A_2} |-> 0]
Next == n < 9 /\ n' = n + 1 /\ f' = [f EXCEPT ![IF n % 2 = 0 THEN m ELSE A_2] = n]
Inv == f[m] < 9 /\ (n < 6 \/ f[B_1] = 0)
====
