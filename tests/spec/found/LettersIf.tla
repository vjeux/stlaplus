---- MODULE LettersIf ----
(* TLC's fingerprint takes the low eight bits of each character. So the strings "Ω" and "©" make one state for TLC, although they are not equal. When they come out of an IF, code only has the name of a string in a register, and has to know what it
   is before that gets into a state. They come late, when there is code already. *)
EXTENDS Integers
VARIABLES n, m, r
Init == n = 0 /\ m = "m" /\ r = [a |-> "m", b |-> 0]
Next == /\ n < 40 /\ n' = n + 1
        /\ \E x \in 1..2 : /\ m' = (IF n < 20 \/ n > 30 THEN "m" ELSE IF x = 1 THEN "Ω" ELSE "©")
                           /\ r' = [r EXCEPT !.a = CASE n < 25 -> "m" [] x = 1 -> "bΩ" [] OTHER -> "b©", !.b = n % 3]
====
