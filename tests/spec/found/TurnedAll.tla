---- MODULE TurnedAll ----
(* In an action, TLC goes through \A j \in 1..3 : P in the order 1, 3, 2; in an expression in the order 1, 2, 3. Both times it ends with the first member that is FALSE. PrintT shows whether it has come to number 3, in one step for each of the
   conditions. They stand in an action, but as a part of something that only says whether it holds: how many witnesses there are, or a recursive operator. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS a, b, c
VARIABLES n, s
P(k, j) == IF j = 3 THEN IF n = 20 + 5 * k THEN PrintT(<<k, n>>) ELSE TRUE ELSE j # 2
RECURSIVE R(_, _), Q(_, _)
R(k, i) == IF i = 0 THEN TRUE ELSE (\A j \in 1..3 : P(k, j)) /\ R(k, i - 1)
Q(k, i) == IF i = 0 THEN \A j \in 1..3 : P(k, j) ELSE i < 9 /\ Q(k, i - 1)
C == \/ \E x \in 1..2 : \A j \in 1..3 : P(1, j)
     \/ \E x \in {{1, 2, 3}, {4, 5, 6}} : \A j \in x : P(2, j) /\ j < 4
     \/ \E x \in {a, b, c} : LET y == x IN IF y = b THEN \A j \in 1..3 : P(3, j) ELSE FALSE
     \/ (n % 4 = 0 => R(4, 1)) /\ n % 4 = 0
     \/ \A k \in 1..(n % 4) : \E x \in 1..2 : \A j \in 1..3 : P(5, j)
     \/ \A k \in 1..(n % 4) : R(6, 1) \/ k = 2
     \/ (\A j \in 1..3 : P(7, j)) = TRUE
     \/ \A k \in 1..(n % 3) : Q(8, 1) \/ k = 2
Init == n = 0 /\ s = <<>>
Next == n < 100 /\ n' = n + 1 /\ (C \/ UNCHANGED s) /\ s' = <<>>
====
