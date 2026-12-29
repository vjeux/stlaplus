---- MODULE WithFarAway ----
\* Only some of the definitions of the instance use what is replaced, and others only through further ones; they are called so often that they have frames of their own.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
J(p) == INSTANCE WithFarAwayIn WITH k <- 3, v <- p
Ask(q) == <<J(q)!E(q), J(y)!Y(q), J(q + y)!R(4), J(q)!E(J(y)!A(1))>>
Init == x = 0 /\ y = 2 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (y + x) % 5 /\ out' = Ask(x)
====
