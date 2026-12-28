---- MODULE PrimeOfAnArgument ----
\* A variable that is passed on, and somebody asks for its value in the next state.
EXTENDS Integers, Sequences, TLC
VARIABLES n, m
Nx(x) == x'
Top == Nx(n)
Two(x, y) == <<x, y', x'>>
Mid == Two(n, n)
Deep(x) == LET y == x IN <<y, Nx(y), Nx(x)>>
Rec == [a |-> n, b |-> Nx(n)]
Ex == \E z \in {1, 2} : Nx(n) = z
Ch == ENABLED (n' = 3 /\ Nx(n) = 3)
F(x) == [i \in 1..2 |-> Nx(x) + i]
Init == n = 0 /\ m = 0
Next == n < 5 /\ n' = n + 1 /\ m' = <<Top, Mid, Deep(n), Rec, Ex, F(n)>>
Seen == PrintT(<<m, Ch>>)
====
