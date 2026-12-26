---- MODULE BehindTheEnd ----
(* Sequences of tuples with different lengths, and of records with such tuples. In the row of a state, all words of an element that is not there are 0. So `v`, which always has the length 1, has the length 0 as such
   an element: else one state has two rows, and counts twice. *)
EXTENDS Integers, Sequences
VARIABLES n, v, w, a, b, s, x
Init == n = 0 /\ v = <<TRUE>> /\ w = <<FALSE, FALSE>> /\ a = <<>> /\ b = <<>> /\ s = <<>> /\ x = [k |-> 0, t |-> <<>>]
Next == /\ n < 6 /\ n' = n + 1 /\ v' = v
        /\ \/ w' \in {<<>>, <<TRUE>>, <<TRUE, FALSE>>} /\ a' = (IF Len(a) < 2 THEN a \o <<v, w>> ELSE <<w>>) /\ UNCHANGED <<b, s, x>>
           \/ w' = <<TRUE>> /\ a' = <<>> /\ b' = (IF Len(b) < 3 THEN Append(b, IF n % 3 = 0 THEN w ELSE v) ELSE <<w>>) /\ UNCHANGED <<s, x>>
           \/ \E j \in 0..1 : x' = [k |-> j, t |-> IF j = 0 THEN <<j>> ELSE <<>>] /\ s' = (IF Len(s) < 2 THEN s \o <<[k |-> j, t |-> <<2, 1>>]>> ELSE <<x>>) /\ UNCHANGED <<w, a, b>>
====
