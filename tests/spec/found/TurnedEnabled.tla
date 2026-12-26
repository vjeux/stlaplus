---- MODULE TurnedEnabled ----
(* ENABLED goes through \A as a step does: the first member, then from the last one to the second. PrintT shows whether it has come to number 3, before number 2 ends it. In E2, nobody knows how many members there are. *)
EXTENDS Integers, Sequences, TLC
VARIABLES n, s, t
P(k, j) == IF j = 3 THEN IF n = 20 + (5 * k) THEN PrintT(<<k, n>>) ELSE TRUE ELSE j # 2
Init == n = 0 /\ s = <<>> /\ t = <<7, 7, 7>>
Next == n < 90 /\ n' = n + 1 /\ UNCHANGED s /\ t' = [i \in 1..(3 + (n % 3)) |-> [of |-> i * n, at |-> {i, n}]]
E1 == ENABLED (n < 90 /\ (\A j \in 1..3 : P(1, j)) /\ n' = n /\ s' = s /\ t' = t)
E2 == ENABLED (n < 90 /\ (\A j \in DOMAIN t : P(2, j)) /\ n' = n /\ s' = s /\ t' = t)
E3 == ENABLED (n < 90 /\ (\A j \in DOMAIN t : \E k \in 1..2 : P(3, j) /\ k = 2) /\ n' = n /\ s' = s /\ t' = t)
E4 == ENABLED (n < 90 /\ n' = n + 1 /\ (\A j \in {1, 2, 3} : P(4, j) \/ n' = j) /\ s' = s /\ t' = t)
E5 == ENABLED (n < 90 /\ (\A j \in 1..(n % 3) : j > 5) /\ n' = n /\ s' = s /\ t' = t)
Inv == (E1 \/ TRUE) /\ (E2 \/ TRUE) /\ (E3 \/ TRUE) /\ (E4 \/ TRUE) /\ (n < 90 => (E5 <=> (n % 3 = 0)))
====
