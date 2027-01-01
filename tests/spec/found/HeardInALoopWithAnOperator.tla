---- MODULE HeardInALoopWithAnOperator ----
\* The loop asks an operator that the definition gets.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
Ask(F(_), k) == {i \in 1..3 : F(i) > k}
Says(k) == Print(<<"says", k>>, k)
State(k) == k + n
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<Ask(Says, 1), Ask(Says, 1), Ask(State, 1), Ask(State, 1), Ask(LAMBDA i : i + 2, 1), Ask(LAMBDA i : i, 1)>>
====
