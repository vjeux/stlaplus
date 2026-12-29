---- MODULE WithSwapped ----
\* The module has an x and a y of its own, and each instance puts something in place of both at once. What stands there sees the names of the outer module: with x <- y, y <- x they are exchanged.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
J == INSTANCE WithSwappedIn WITH k <- 1, x <- y, y <- x
J2(x1, y1) == INSTANCE WithSwappedIn WITH k <- 4, x <- y1 + 1, y <- x1
Ask(q) == <<J!D(q), J!E(q), J2(q, y)!E(1)>>
Init == x = 0 /\ y = 2 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (y + x) % 5 /\ out' = Ask(x)
====
