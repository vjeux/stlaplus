---- MODULE KeptInAViewW1 ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, b
Init == n = 0 /\ b = 0
Next == n < 6 /\ n' = n + 1 /\ b' = n % 2
Q == (LET f == [p \in {1, 2} \X {1} |-> p[1]] IN (n = 3 => (Tail(<<1, f>>)[1] = Tail(<<1, f>>)[1])) /\ (b = 0 => (DOMAIN f # ({1} \X {"a", "b"}))))
X == <<n, b, Q>>
====
