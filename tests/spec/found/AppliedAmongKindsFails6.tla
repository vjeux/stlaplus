---- MODULE AppliedAmongKindsFails6 ----
\* Lists with a model value beside numbers or strings: TLC compares the argument with them one after the other, and as soon as it can't compare two, it fails. Which one comes first depends on the order in the list.
EXTENDS Integers, TLC
CONSTANTS M, O
VARIABLES n, out
F == [k \in {M, 1, 5} |-> k]
G == [k \in {M, "a", "b"} |-> k]
H == (5 :> "five") @@ (M :> "m") @@ (1 :> "one")
D(f, g, h, i) == IF i = 3 THEN "a" \in DOMAIN f ELSE <<f[1], g["a"], h[5]>>
Init == n = 0 /\ out = 0
Next == n < 6 /\ n' = n + 1 /\ out' = D(F, G, H, n)
====
