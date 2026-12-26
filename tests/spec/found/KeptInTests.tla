---- MODULE KeptInTests ----
(* Functions that TLC keeps as they were written, in an invariant, a constraint and a property. Nobody can see there which kind of function it is, so the code goes on. But it matters which of the values TLC works out:
   `late` fails for its second argument as soon as n is 40. The invariant and `Once` apply it to 1 first, and TLC never looks at the second value. It does not remember what it finds for a name with a prime: so in `All` it
   works out `late` once more for DOMAIN, with all of its values, and fails there. *)
EXTENDS Integers, Sequences
VARIABLES n, a, f
early == [i \in 1..2 |-> n + i]
late == [i \in 1..2 |-> IF i = 2 THEN 10 \div (40 - n) ELSE n]
Init == n = 0 /\ a = 0 /\ f = <<1, 2>>
Next == n < 60 /\ n' = n + 1 /\ a' \in 0..2 /\ f' = <<n, a>>
Below(g) == g[1] < 100 /\ Len(g) = 2 /\ g = <<g[1], g[2]>>
First(g) == g[1] < 100 /\ DOMAIN g = 1..2
Inv == Below(early) /\ First(late)
Sum(g) == g[1] < 100 /\ g[2] = n + 2
Con == Sum(early)
Once(g) == g[1] >= 0 /\ g'[1] = g[1] + 1
All(g) == g'[1] >= 0 /\ DOMAIN g' = 1..2
Prop == [][Once(late) /\ All(early) /\ (n > 20 => All(late))]_<<n, a>>
====
