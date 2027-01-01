---- MODULE HeardInTwoOperators ----
\* Ask gets different operators with the same number: one prints, one draws, one adds n, one is quiet. Each call has to give what its own operator gives.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
Ask(F(_), k) == F(k) + Cardinality({i \in 1..5 : i # k})
Says(k) == Print(<<"says", k>>, k)
Plus(k) == k + 10
State(k) == k + 100 * n
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<Ask(Says, 1), Ask(Says, 1), Ask(Plus, 1), Ask(Plus, 1), Ask(State, 1), Ask(State, 1), Ask(LAMBDA i : i + 20, 1), Ask(LAMBDA i : i + 30, 1)>>
====
