---- MODULE WithNested ----
\* Instances inside of an instance, with the same names in all three modules.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
J == INSTANCE WithNestedIn WITH k <- 2, x <- y
P(p) == INSTANCE WithNestedIn WITH k <- 1, x <- p + x
Ask(q) == <<J!D(q), J!E(q), P(q)!D(1), P(y)!E(q), J!J!D(q), P(1)!P(q)!E(2)>>
Init == x = 0 /\ y = 2 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (y + x) % 5 /\ out' = Ask(x)
====
