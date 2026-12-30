---- MODULE FunctionsThatUseEachOther ----
\* Two functions use each other through a LET inside of the first one, and a third one uses itself through an operator that gets it as an argument.
\* compiler: -Dstla.compile.first=0
EXTENDS Integers, FiniteSets
VARIABLES n, a, b
Ev(k) == LET ev[x \in 0..k] == LET od[y \in 0..k] == IF y = 0 THEN 0 ELSE ev[y - 1] + 2 IN IF x = 0 THEN 1 ELSE od[x - 1] + 1 IN ev[k]
Op(f, x) == IF x <= 0 THEN 0 ELSE f[x - 1]
Th(k) == LET t[x \in 0..k] == 1 + Op(t, x) IN t[k]
Init == n = 0 /\ a = 0 /\ b = 0
Next == n < 12 /\ n' = n + 1 /\ a' = Ev(n) /\ b' = Th(n)
Inv == n < 11 \/ Ev(n) = Th(n + 1)
====
