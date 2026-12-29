---- MODULE AnswersWithoutEnd ----
\* Ever new arguments, and large answers.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
F(n) == {i \in 0..19 : \E j \in 0..1 : (i * n + j) % 7 = 3}
G(n, m) == [i \in 0..30 |-> {j \in 0..20 : \E k \in 0..1 : (i * j + n + k) % 11 = m}]
Many(n) == Cardinality({F(i + n * 300) : i \in 0..299}) + Cardinality({G(i, n % 3) : i \in 0..59})
Asked(z) == IF z > 90 THEN <<>> ELSE <<Many(z), Many(z), Many(z + 1)>>
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 12 /\ x' = x + 1 /\ y' = 1 - y /\ out' = Asked(x)
====
