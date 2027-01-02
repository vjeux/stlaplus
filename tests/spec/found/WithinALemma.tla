---- MODULE WithinALemma ----
\* The name of a lemma stands for its formula, and I(x)!Same puts x in place of the constant of its module. Small prints what it asks for.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
I(x) == INSTANCE WithinLemmas WITH K <- x
Two == 2
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<\A x \in 1..3 : I(x)!Same /\ I(x + 1)!Text, I(Two)!Small, I(5)!Small, \E x \in {2} : I(x)!Small, I(n)!Small>>
====
