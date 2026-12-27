---- MODULE MemberOfMade ----
\* Up is a filter over a set that TLC does not list, and it has made that value before the search. Whether a sequence is in it is a condition on the sequence.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES x, y, z
Seqs == UNION {[1..n -> 0..2] : n \in 1..4}
Up == {s \in Seqs : \A i, j \in 1..Len(s) : i < j => s[i] <= s[j]}
Init == x \in Seqs /\ y \in 0..3 /\ z = 0
Inside == Len(x) < 3 \/ x \in Up \/ x[1] > 0 \/ x[2] > 0 \/ y < 3
Next == FALSE /\ UNCHANGED <<x, y, z>>
====
