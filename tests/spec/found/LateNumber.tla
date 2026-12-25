---- MODULE LateNumber ----
(* `Many` takes too long to be worked out ahead of time, and all that it reads is known. So the code asks for it with a number that stands in no other place of the code. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, a, q
Lim(p) == SubSeq(p, 1, 3)
A == a' = 4 /\ q' = q
B == a' = 0 /\ q' = SortSeq(Lim(Append(<<1, 2, 2>>, a)), LAMBDA x, y : x > y)
C == a' = Len(Lim(Append(<<1, 2, 2>>, a))) /\ q' = SortSeq(Lim(<<n % 2, 2, 2>>), LAMBDA x, y : x > y)
Init == n = 0 /\ a \in 0..4 /\ q = <<a>>
Next == n < 30 /\ n' = n + 1 /\ (A \/ B \/ C)
Inv == n < 20 \/ PrintT(<<n, a, q>>)
====
