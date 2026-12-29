---- MODULE Named ----
(* The same with a string that is new behind the first place. TLC has strings in the order in which they were made, and the alias shows it: at the first place the sum comes first in the set, and behind it "ab" does. No number in this module has the digits of the sum, because the parser would have made that string already. *)
EXTENDS Integers, Sequences, TLC
VARIABLES n, s
Init == n = 0 /\ s = "a"
Up == n < 3000 /\ n' = n + 1 /\ s' = IF n = 50 THEN "a" \o "b" ELSE s
Back == n > 0 /\ n' = 0 /\ UNCHANGED s
Next == Up \/ Back
Spec == Init /\ [][Next]_<<n, s>> /\ WF_<<n, s>>(Next)
Prop == <>(n = 2000)
Shown == [n |-> n, l |-> {ToString(3 + 4), "a" \o "b"}]
====
