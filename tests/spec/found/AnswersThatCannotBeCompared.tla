---- MODULE AnswersThatCannotBeCompared ----
\* A set with a number and a string: which one stands first decides whether TLC finds the number.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
F(s) == IF \A i \in 0..1 : \E j \in 0..1 : j >= i THEN 3 \in s ELSE FALSE
G(n) == {n, "a"}
H(n) == {"a", n}
T(n) == <<F({n, "a"}), F({n, "a"}), F({n, 4, "a"})>>
Asked(z) == IF z > 90 THEN <<>> ELSE <<T(3), T(3), IF z = 2 THEN F({"a", 3}) ELSE 0>>
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ y' = 1 - y /\ out' = Asked(x)
====
