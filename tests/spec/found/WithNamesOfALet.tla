---- MODULE WithNamesOfALet ----
\* A name of a LET, of a quantifier or an argument stands in place of the variable of an instance. Each is worked out once, when the first one asks for it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
J(p) == INSTANCE WithNamesOfALetIn WITH v <- p
Ask(q) == LET z == Print(<<"z", q>>, q + 1) w == Print("w", 3) IN <<J(z)!T(1), J(w)!U(0), J(w)!U(q), {J(i + z)!V(i) : i \in {1, 2}}, \E i \in {3, 4} : J(i)!T(z) = 5>>
Init == x = 0 /\ y = 2 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (y + x) % 5 /\ out' = Ask(x)
====
