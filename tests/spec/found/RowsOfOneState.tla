---- MODULE RowsOfOneState ----
EXTENDS Integers, Sequences, TLC
VARIABLES n, v, w, q
Init == n = 0 /\ v = <<TRUE>> /\ w = <<FALSE, FALSE>> /\ q = <<>>
Next == \/ n < 30 /\ n' = n + 1 /\ v' = v /\ w' \in {<<>>, <<TRUE, FALSE>>} /\ q' = q
        \/ n' = n /\ v' = v /\ w' = <<TRUE>> /\ q' = (IF Len(q) < 1 THEN q \o <<v, w>> ELSE <<w>>)
====
