---- MODULE ViewWords ----
(* A view with the variables whose forms only the analysis finds: a range, a list of values of several kinds, a few sets with a bit for each member, a sequence of ranges. Two states that only differ in what the view leaves out are one state,
   and TLC goes on from the one that it has found first: PrintT shows which one that is. Afterwards m has more members than there is room for. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, r, k, u, q, m, t
Init == n = 0 /\ r = 3 /\ k = "none" /\ u = {{1}} /\ q = <<>> /\ m = {} /\ t = 0
Next == /\ n < 30 /\ n' = n + 1
        /\ r' = (r * 5 + 1) % 13
        /\ k' = (IF n % 4 = 0 THEN <<"at", n % 3>> ELSE IF n % 4 = 1 THEN "none" ELSE IF n % 4 = 2 THEN {n % 3} ELSE TRUE)
        /\ \E x \in 1..3 : /\ u' = {{n % 7, 10 + (n % 11)}} \cup (IF n % 3 = 0 THEN {} ELSE {{n % 5}})
                           /\ q' = (IF Len(q) > 3 THEN <<>> ELSE Append(q, (n * n) % 9))
                           /\ m' = {[of |-> x, at |-> {j \in 1..n : (j * x) % 4 = 1}]} \cup (IF n > 20 THEN {{y, n} : y \in 1..x} ELSE {})
                           /\ t' = x * n
        /\ (n % 4 = 1 => PrintT(<<n, r, k, u, q, m, t>>))
View == <<r, k, <<u>>, q>>
Inv == n < 29 \/ Cardinality(u) < 3
====
