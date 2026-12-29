---- MODULE SeqOfAConstant ----
(* x \in Seq(S) with a constant S: TLC looks at one element after the other and ends at the first one that is not in S. In state 22 the second element is of another kind than the members of S, but the first one is not in S either, so TLC says FALSE. In state 35 the first one is in S, and TLC fails. *)
EXTENDS Integers, Sequences
VARIABLES n, q, r, h
S == [t : {"req", "ack"}, c : 0..3]
T == [a : Seq(S), b : 0..1]
Bad == [t |-> "rel", c |-> 0]
Good == [t |-> "ack", c |-> n % 4]
Init == n = 0 /\ q = <<>> /\ r = <<>> /\ h = 0
Next == /\ n < 40 /\ n' = n + 1
        /\ q' = IF Len(q) > 2 THEN Tail(q) ELSE Append(q, IF n % 11 = 3 THEN Bad ELSE Good)
        /\ r' = CASE n = 20 -> <<Bad, 7>> [] n = 33 -> <<Good, 7>> [] OTHER -> <<Good, Good>>
        /\ h' = <<q \in Seq(S), [a |-> q, b |-> n % 3] \in T>>
Inv == r \in Seq(S) \/ n = 21
====
