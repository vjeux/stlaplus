---- MODULE WithinALemmaOfTwoArguments ----
\* The lemma gets two arguments, and Swap hands on its own ones the other way round. Some are numbers, some names of a loop, and one is a variable.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
I(x, y) == INSTANCE WithinLemmaOfTwo WITH K <- x, Q <- y
Swap(x, y) == I(y, x)!Small /\ I(x, y)!Small
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<Swap(1, 2), \A x \in 1..2, y \in 3..4 : I(y, x)!Same /\ I(x, y)!Small, I(n, 2)!Small, I(2, n)!Small>>
====
