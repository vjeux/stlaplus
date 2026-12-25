---- MODULE ListedLater ----
(* TLC keeps `t` as it is written, because one of the sets in it is not listed. So the filter is only worked out for {1}, and does not fail. *)
EXTENDS Integers
VARIABLES n, m, s
Init == n = 0 /\ m = 0 /\ s = {{0}, {1}}
Next == n < 50 /\ n' = n + 1 /\ m' \in 0..3 /\ s' \in {s, {{n % 4}, {1}}}
Inv == LET t == UNION {s, SUBSET {2}} IN {1} \in {x \in t : IF n > 40 /\ x # {1} THEN 1 \div (n - n) = 1 ELSE TRUE}
====
