---- MODULE OwnOddRecord ----
EXTENDS Integers, OwnOdds
\* java: OwnOdds
\* A record with a field twice: TLC takes the first one. The evaluator looked first where the field was in the last record.
VARIABLE n
A(r) == r.a
Init == n = 0
Next == n' = (n + 1) % 60
Inv == n < 40 \/ (A([Z |-> 9, a |-> 8]) = 8 /\ A([Z |-> 9, a |-> 7]) = 7 /\ A(Odd(2)) = 1)
====
