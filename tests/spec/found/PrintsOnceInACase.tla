---- MODULE PrintsOnceInACase ----
\* A CASE that compares the same name with one string after the other: TLC works the name out once, also if its value prints. In the next state, and under ENABLED, it does it again.
EXTENDS Naturals, TLC
VARIABLE n
Say(x) == IF PrintT(<<"asked", x>>) THEN IF x = 0 THEN "a" ELSE IF x = 1 THEN "b" ELSE "c" ELSE "d"
Kind(k) == CASE k = "x" -> 1 [] k = "b" -> 2 [] k = "a" -> 3 [] OTHER -> 4
Field(r) == CASE r.k = "x" -> 1 [] r.k = "b" -> 2 [] r.k = "a" -> 3 [] OTHER -> 4
Two(k) == Kind(k) + (IF ENABLED (n' = n + 1 /\ (k)' = k) THEN 0 ELSE 10) + (CASE k = "x" -> 1 [] k = "b" -> 2 [] k = "c" -> 3 [] OTHER -> 4)
In(x) == LET k == Say(x) IN CASE k = "x" -> 1 [] k = "c" -> 2 [] k = "b" -> 3 [] OTHER -> Kind(k)
Init == n = 0
Next == n < 3 /\ n' = n + 1
Inv == PrintT(<<"sum", Kind(Say(n)), Field([k |-> Say(n)]), In(n), Two(Say(n))>>)
====
