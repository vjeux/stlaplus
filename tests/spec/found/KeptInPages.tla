---- MODULE KeptInPages ----
\* many states
\* The same as in KeptOnDisk with pages that the code has filled. One state has 19,384 next states: two full pages and 3,000 more, and the next states of these fill the third page before TLC has taken its first state. So all of them go through the disk,
\* and their next states have a list, also those on the last page, which is never full: for all of them the first member is <<3, 1>>. One state that prints makes sure that the code does not stop at the end of a page by chance.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES p, n, f, x
A == {3, 4} \X {1}
Some == {0, 5191, 5192, 13383, 13384, 16383, 16384, 16400, 19383}
Init == p = 0 /\ n = 0 /\ f = [s |-> <<A, 1>>, t |-> A] /\ x = <<0, 0>>
Next == \/ p < 5 /\ p' = p + 1 /\ UNCHANGED <<n, f, x>>
        \/ p = 5 /\ p' = 6 /\ n' \in 0..19383 /\ UNCHANGED <<f, x>>
        \/ p = 6 /\ p' = 7 /\ (IF n = 100 THEN PrintT(n) ELSE TRUE) /\ UNCHANGED <<n, f, x>>
        \/ p = 7 /\ n \in Some /\ p' \in {8, 9} /\ (IF p' = 8 THEN x' \in f.t \cup {<<9, 1>>} ELSE x' \in f.s[1] \cup {<<9, 1>>}) /\ UNCHANGED <<n, f>>
Say == p > 7 => PrintT(<<n, p, x>>)
====
