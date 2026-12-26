---- MODULE LettersKnown ----
(* Here each action has one of the strings as it is written: alone, in a tuple, in a record, and in a sequence that grows. *)
EXTENDS Integers, Sequences
VARIABLES n, m, q
Init == n = 0 /\ m = <<"m", [a |-> "m"]>> /\ q = <<"m">>
A == n \in 20..24 /\ m' = <<"Ω", [a |-> "m"]>> /\ q' = q
B == n \in 20..24 /\ m' = <<"©", [a |-> "m"]>> /\ q' = q
C == n \in 25..29 /\ m' = <<"m", [a |-> "Ω"]>> /\ q' = <<"m">>
D == n \in 25..29 /\ m' = <<"m", [a |-> "©"]>> /\ q' = <<"m">>
E == n > 29 /\ m' = <<"m", [a |-> "m"]>> /\ q' = Append(<<"m">>, "Ω")
F == n > 29 /\ m' = <<"m", [a |-> "m"]>> /\ q' = Append(<<"m">>, "©")
Next == n < 40 /\ n' = n + 1 /\ ((n < 20 /\ UNCHANGED <<m, q>>) \/ A \/ B \/ C \/ D \/ E \/ F)
====
