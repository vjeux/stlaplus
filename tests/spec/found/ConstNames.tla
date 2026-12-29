---- MODULE ConstNames ----
\* The definitions in place of the constants get their values one after the other: K's uses OpL, which has none yet, and M's uses it, too, when it has one.
EXTENDS Integers, TLC
CONSTANTS K, L, M
VARIABLES v, out
OpL == Print("L", 5)
Uses(a) == IF a > 100 THEN 0 ELSE a + OpL
OpK == Uses(1)
OpM == Uses(2) + Uses(3)
Init == v = 0 /\ out = <<>>
Next == v < 3 /\ v' = v + 1 /\ out' = <<K, M, Uses(v)>>
====
