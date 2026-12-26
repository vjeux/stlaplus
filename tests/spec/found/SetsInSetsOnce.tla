---- MODULE SetsInSetsOnce ----
(* The same set of sets, made in several ways, is one state. From t = 0 and t = 1 comes {}, and the member that is not there would be another one each time. The number of states tells. *)
EXTENDS Integers
VARIABLES n, s, t
Init == n = 0 /\ s = {} /\ t = 0
Next == n < 60 /\ n' = n + 1 /\ t' \in 0..3 /\ s' = {{t, 10 + (n % 7), i} : i \in {j \in {3} : t > 1}} \cup (IF n % 2 = 0 THEN {} ELSE {{5, 10 + (n % 4)}, {t, 12}} \ {{t, 12}})
====
