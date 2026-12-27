---- MODULE KeptOnDisk ----
\* many states
\* TLC keeps {3, 4} \X {1} as it was written, and {<<9, 1>>} together with it is another such set, which begins with <<9, 1>>. But TLC writes each full page of 8,192 states to its disk, and there the set becomes a list like any other. With a list the
\* union is a list, too, and that is in order. So the next states of 8193 begin with <<3, 1>>, and those of 16385 with <<9, 1>>: the last page is not full. The same holds for a set that is a part of another value.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, f, x, y
A == {3, 4} \X {1}
Init == n \in 0..19999 /\ f = [s |-> <<A, 1>>, t |-> A] /\ x = <<0, 0>> /\ y = 0
Next == x = <<0, 0>> /\ n \in {5, 8000, 8191, 8192, 8193, 16383, 16384, 16385, 19000} /\ y' \in 1..2 /\ (IF y' = 1 THEN x' \in f.t \cup {<<9, 1>>} ELSE x' \in f.s[1] \cup {<<9, 1>>}) /\ UNCHANGED <<n, f>>
Say == y > 0 => PrintT(<<n, y, x>>)
====
