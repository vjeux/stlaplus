---- MODULE EntryThatIsNotThere12 ----
\* A string as the place in a function on numbers that begin at 0: a string is no number, also not 0.
EXTENDS Integers, Sequences, TLC
VARIABLES n, out
F == [i \in 0..3 |-> [j \in 0..2 |-> i + j]]
G == [s \in {"a", "b"} |-> [t \in {"a", "b"} |-> <<s, t>>]]
D(f, x) == LET z == x IN <<z, z = x, f[x]["a"], \E i \in 1..2 : i = 3>>
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<PrintT(n), D(IF n < 3 THEN G ELSE F, IF n < 3 THEN "b" ELSE 1)>>
====
