---- MODULE KeptPartOnDisk ----
\* many states
\* As KeptInPages, but the set is only a part of a value that has one number: f can be functions of different kinds, and one of them has the set in it. After its page was on the disk, that part is a list, too, and the union with it.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES p, n, f, x
Init == p = 0 /\ n = 0 /\ f = <<{3, 4} \X {1}, "other">> /\ x = <<0, 0>>
Next == \/ p < 5 /\ p' = p + 1 /\ UNCHANGED <<n, x>> /\ f' = (IF p = 2 THEN [s |-> 1, a |-> 2, t |-> 3] ELSE <<{3, 4} \X {1}, "other">>)
        \/ p = 5 /\ p' = 6 /\ n' \in 0..19383 /\ UNCHANGED <<f, x>>
        \/ p = 6 /\ n \in {0, 8191, 8192, 16383, 16384, 19383} /\ p' = 7 /\ x' \in f[1] \cup {<<9, 1>>} /\ UNCHANGED <<n, f>>
Say == p = 7 => PrintT(<<n, x>>)
====
