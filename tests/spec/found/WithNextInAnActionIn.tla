---- MODULE WithNextInAnActionIn ----
EXTENDS Integers, TLC
CONSTANT k
VARIABLES v, w
Sum(a) == a + v' * 10 + v * 100 + k
Wide(a) == IF a > 90 THEN 0 ELSE LET b == a + k IN b + v' + v * 10 + (IF b = 3 THEN k ELSE k + 1) + (IF b = 4 THEN k ELSE k + 2) + (IF b = 5 THEN w' ELSE w)
Far(a) == IF a > 90 THEN 0 ELSE Sum(a) + Wide(a + 1) * 1000
Up(a) == v' = v + a
Act == v < 4 /\ Up(1) /\ PrintT(<<"act", Sum(1), Wide(v), Far(2)>>)
Con == PrintT(<<"con", v, w>>)
====
