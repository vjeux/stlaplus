---- MODULE WarnedByInvariant ----
\* warnings
\* compiler: -Dstla.compile.after=30
(* No temporal property. The invariant warns in one state and holds, and the next step leaves its variable alone: TLC evaluates it again and warns once more. The compiler left the condition out. With 30 states before there is code, that begins between the two warnings. *)
EXTENDS Integers, TLC
VARIABLES n, f
Init == n = 0 /\ f = [i \in 1..2 |-> 0]
Next == \/ n < 40 /\ n # 30 /\ n' = n + 1 /\ f' = IF n = 29 THEN [f EXCEPT ![1] = 1] ELSE f
        \/ n = 30 /\ n' = 100 /\ f' = f
I == IF f[1] = 1 THEN [f EXCEPT ![3] = 0] = f ELSE TRUE
====
