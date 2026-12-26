---- MODULE RecDeep ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, m
RECURSIVE Down(_, _)
Down(x, a) == IF x <= 0 THEN a ELSE Down(x - 1, (a * 3 + x) % 1009)
RECURSIVE Grow(_)
Grow(x) == IF x <= 0 THEN {} ELSE {x * x} \cup Grow(x - 1)
RECURSIVE Tup(_)
Tup(x) == IF x <= 0 THEN <<>> ELSE <<x, Tup(x - 1)>>
RECURSIVE Pow(_)
Pow(t) == IF t = {} THEN {{}} ELSE LET x == CHOOSE x \in t : TRUE IN LET p == Pow(t \ {x}) IN p \cup {y \cup {x} : y \in p}
Init == n = 0 /\ m \in {1, 7, 90}
Next == n < 9 /\ n' = n + 1 /\ m' = (IF n % 2 = 0 THEN m + Down(m * 3, n) ELSE Cardinality(Grow(m % 13)) + n)
Inv == n < 2 \/ PrintT(<<n, m, Down(m, 0), Grow(n), Tup(n % 5), Pow(1..(n % 4)), Pow({m, n} \cap 1..8)>>)
====
