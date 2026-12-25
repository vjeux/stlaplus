---- MODULE RowsOfOneState2 ----
EXTENDS Integers, Sequences, TLC
VARIABLES n, v, w, q
Init == n = 0 /\ v = <<TRUE>> /\ w = <<1, 2>> /\ q = <<>>
Next == \/ n < 30 /\ n' = n + 1 /\ v' = v /\ w' \in {<<>>, <<1, 0>>} /\ q' = q
        \/ n' = n /\ v' = v /\ w' = <<1>> /\ q' = (IF Len(q) < 1 THEN q \o <<<<1>>, w>> ELSE <<w>>)
====
