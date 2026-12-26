---- MODULE LettersTable ----
(* The same for strings that code takes out of a table: an element of a constant tuple, or a field of one of a few constant records. *)
EXTENDS Integers, Sequences
VARIABLES n, m, k, f
Names == <<"m", "Ω", "©">>
Fields == [a |-> [w |-> "Ω", i |-> 1], b |-> [w |-> "©", i |-> 1], c |-> [w |-> "m", i |-> 1]]
Init == n = 0 /\ m = "m" /\ k = 1 /\ f = "m"
Next == /\ n < 60 /\ n' = n + 1
        /\ \E x \in {"a", "b"} : /\ k' = (IF n < 19 \/ n > 30 THEN 1 ELSE IF x = "a" THEN 2 ELSE 3)
                                 /\ m' = (IF n % 2 = 0 THEN Names[k] ELSE Names[IF k = 1 THEN 1 ELSE 5 - k])
                                 /\ f' = (IF n < 45 THEN Fields["c"].w ELSE Fields[x].w)
====
