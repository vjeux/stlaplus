---- MODULE ListedAtOnce ----
(* TLC lists `t` at once, because all sets in it are listed. So the filter is worked out for all of its members, and fails, though nobody asks for it. *)
EXTENDS Integers
VARIABLES n, m, s
Init == n = 0 /\ m = 0 /\ s = {{0}, {1}}
Next == n < 50 /\ n' = n + 1 /\ m' \in 0..3 /\ s' \in {s, {{n % 4}, {1}}}
Inv == LET t == UNION {s, {{2}}} IN <<{x \in t : IF n > 40 /\ x # {1} THEN 1 \div (n - n) = 1 ELSE TRUE}, 1>>[2] = 1
====
