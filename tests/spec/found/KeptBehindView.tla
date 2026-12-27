---- MODULE KeptBehindView ----
\* With a VIEW, TLC only lists what is in the view. So f keeps its own order as long as nobody compares it, and g' \in f begins with <<3, 1>>. After the list was made it would begin with <<1, 1>>.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, f, g
Init == n = 0 /\ f = {<<5, 5>>} /\ g = <<0, 0>>
Next == n < 7 /\ n' = n + 1 /\ (g' \in f \/ (n = 9 /\ f = {<<1, 1>>} /\ g' = g)) /\ f' = IF n = 2 THEN {3} \X {1} \cup {1, 2} \X {1} ELSE f
Say == PrintT(<<n, g>>)
Look == <<n, g>>
====
