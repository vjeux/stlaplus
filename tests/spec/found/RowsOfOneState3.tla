---- MODULE RowsOfOneState3 ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS N, m1, m2
VARIABLES n, c, t, v, u, w, q
vars == <<n, c, t, v, u, w, q>>
Id(p) == p
Val(y) == CASE y = 19 -> <<<<1>>, <<(n % 3), 2>>>>
            [] y = 20 -> <<>>
            [] OTHER -> 0
Look(y, x) == CASE y = 19 -> Len(x \o x)
            [] y = 20 -> (IF x = <<>> THEN 0 ELSE IF Head(x) = x[Len(x)] THEN 1 ELSE 2)
            [] OTHER -> 5
A0 == /\ n < N
      /\ n' = n + 1
      /\ UNCHANGED <<t, v>>
      /\ u' = 20 /\ w' \in {<<TRUE>>, <<TRUE>>}
      /\ q' = (IF Len(q) < 2 THEN q \o <<v, w>> ELSE <<w>>)
      /\ c' = Look(u, w)
A1 == /\ n < N
      /\ n' = n + 1
      /\ t = 20
      /\ UNCHANGED <<t, v>>
      /\ u' = 20 /\ w' \in {<<>>, <<TRUE, FALSE>>}
      /\ q' = q
      /\ c' = Look(u, w)
Init == /\ n = 0 /\ c = 0 /\ t = 20 /\ v = <<TRUE>> /\ u = 20 /\ w = <<FALSE, n = 1>> /\ q = <<>>
Next == A0 \/ A1
Inv0 == t = u => (v = w \/ TRUE)
Inv1 == (v = v) /\ (w = w)
Sym == Permutations({m1, m2})
====
