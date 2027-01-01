---- MODULE HeardInALambda ----
\* A LAMBDA that goes to a definition prints.
EXTENDS Integers, Sequences, FiniteSets, TLC
Ask(F(_), k) == F(k)
D(k) == Ask(LAMBDA i : Print(<<"lambda", i>>, i), k) + Cardinality({i \in 1..5 : i # k})
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1), D(2)>>
====
