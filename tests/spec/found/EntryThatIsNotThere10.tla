---- MODULE EntryThatIsNotThere10 ----
\* A place that nothing stands at, or one of another kind than the function has: the text of TLC names it, and the first times all goes well at the same expression.
EXTENDS Integers, Sequences, TLC
VARIABLES n, out
F == [i \in 0..2 |-> <<i, i + 1>>]
G == [s \in {"a", "b"} |-> <<s, 7>>]
D(f, x, y) == <<f[1], f[x][x + 1]>>
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<PrintT(n), D(IF n < 3 THEN F ELSE G, n, 1)>>
====
