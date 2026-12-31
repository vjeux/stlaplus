---- MODULE AppliedAmongKinds ----
\* Lists with a model value beside numbers or strings: TLC compares the argument with them one after the other, and as soon as it can't compare two, it fails. Which one comes first depends on the order in the list.
EXTENDS Integers, TLC
CONSTANTS M, O
VARIABLES n, out
F == [k \in {M, 1, 5} |-> k]
G == [k \in {M, "a", "b"} |-> k]
H == (5 :> "five") @@ (M :> "m") @@ (1 :> "one")
D(f, g, h, i) == <<f[1], f[M], f[5], g["b"], g[M], h[M], h[5], h[1], 1 \in DOMAIN f, 2 \in DOMAIN f, M \in DOMAIN g, O \in DOMAIN h, "c" \in DOMAIN g, IF i \in DOMAIN f THEN f[i] ELSE 0>>
Init == n = 0 /\ out = 0
Next == n < 6 /\ n' = n + 1 /\ out' = <<D(F, G, H, n), LET f == F h == H IN <<f[1], h[M], n \in DOMAIN h>>>>
====
