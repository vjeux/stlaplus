---- MODULE PrimeInALambda ----
\* The LAMBDA asks for its argument in the next state. That is a name of `D`, which has no prime itself.
EXTENDS Integers, Sequences, TLC
VARIABLES n, g
Ap(F(_), x) == F(x)
E(x) == Ap(LAMBDA q : q' = q, x)
D(y) == E(n)
Prop == [][D(1)]_n
Init == n = 0 /\ g = 0
Next == n < 4 /\ n' = n + 1 /\ g' = g
====
