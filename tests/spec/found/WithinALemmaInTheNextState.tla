---- MODULE WithinALemmaInTheNextState ----
\* The same with a prime: the lemma gets the variable, and a name that stands for it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
I(x) == INSTANCE WithinLemmas WITH K <- x
Ask(x) == I(x)!Same /\ I(x)!Small
Init == n = 0 /\ out = <<>>
Next == n < 3 /\ n' = n + 1 /\ I(n)!Small /\ I(n)!Small' /\ Ask(n) /\ Ask(n)' /\ (\E x \in {n} : I(x)!Small /\ I(x)!Small') /\ out' = <<n, 1>>
====
