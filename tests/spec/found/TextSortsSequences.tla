---- MODULE TextSortsSequences ----
(* Whether a constant has a Seq(S) in it was found out by its text. But to write it, TLC sorts the S, in its one object. So TLC looked for "zz" in a sorted set, and the error had another text. In TLC nobody ever sorts it. *)
EXTENDS Integers, Sequences
VARIABLES n, o
R == Seq({3, 1, 2})
Init == n = 0 /\ o = TRUE
Next == n < 60 /\ n' = n + 1 /\ o' = ((IF n = 49 THEN <<"zz">> ELSE <<3>>) \in R)
====
