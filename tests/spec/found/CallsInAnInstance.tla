---- MODULE CallsInAnInstance ----
\* Definitions with arguments of a module that an instance has: their bodies see what the instance puts in place of constants and variables, also through other definitions, and their arguments mean what they mean at the call.
EXTENDS Integers, Sequences
VARIABLES n, out
P(k) == INSTANCE CallsInAnInstancea WITH K <- k, v <- n
Q == INSTANCE CallsInAnInstancea WITH K <- 3, v <- out
Kk == 100
vv == 7
Init == n = 0 /\ out = 0
Next == n < 5 /\ n' = n + 1 /\ out' = P(3)!One(n) + P(2)!Two(n, Kk) + Len(P(5)!Three(n, Kk, vv)) + (IF P(4)!Deep(3, 0) = 0 THEN 1 ELSE P(4)!Deep(3, 0)) + Q!One(1) + (IF P(6)!Put(n)[2] = Kk THEN 5 ELSE 6)
====
