---- MODULE NumbersGrow ----
(* Nobody knows how large a and b get. Such a number gets 8 bits, from 0 or from -128 on, and 32 when that is not enough, as in blood-tla. a stays inside of the 8 bits, b leaves them: then all rows are written once more, and not for each further bit.
   c begins with a number of more than 8 bits, so it has 32 from the start. All arguments of f get the same room when one of them needs it. *)
EXTENDS Integers
VARIABLES n, k, a, b, c, f
\* form of a: -128..127
\* form of b: 0..255
\* form of c: number
Init == n = 0 /\ k = 0 /\ a = 0 /\ b = 0 /\ c = 1000 /\ f = [i \in 1..4 |-> 0]
Next == /\ n < 60 /\ n' = n + 1 /\ k' \in 0..3
        /\ a' = (IF a > 100 THEN -100 ELSE a + k) /\ b' = b + n * k /\ c' = c + n /\ f' = [f EXCEPT ![k + 1] = @ + n * n * n * n]
View == <<n, k>>
====
