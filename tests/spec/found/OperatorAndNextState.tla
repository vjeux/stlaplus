---- MODULE OperatorAndNextState ----
\* A definition gets an operator that asks for the next state. So the names of its LETs, of its loops and its own arguments are asked for there, too, although nothing in its text says so. No constant and no instance.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, out
Later(y) == y'
Mix(y) == y' * 2 + y
Same(y) == y + 1
G(F(_), x) == LET y == x + 7 IN F(y) + y * 100
H(F(_), x) == LET L(w) == F(w) + x
                  y == x + 1
              IN L(y) + y + F(y)
Map(F(_), s) == [i \in 1..Len(s) |-> LET z == s[i] * 2 IN F(z) + z]
Both(F(_), x) == G(F, x) + G(LAMBDA v : F(v) + 1, x + 1)
Some(F(_), S) == {x \in S : LET y == x + n IN F(y) > y}
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<G(Later, n), G(Same, n), H(Later, n), H(Same, n), Map(Later, <<n, n + 1>>), Map(Mix, <<n, 3>>), Both(Later, n), Both(Mix, n + 1), Cardinality(Some(Later, 0..3)), Some(Same, 0..n)>>
====
