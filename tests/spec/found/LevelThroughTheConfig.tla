---- MODULE LevelThroughTheConfig ----
EXTENDS Naturals
CONSTANT Op(_)
VARIABLE x
Live(v) == <>(x = v)
Init == x = 0
Later == x' = (IF x = 9 THEN Op(3) ELSE 1)
Other == (IF x = 9 THEN Op(3) ELSE 1)'
Act == x < 3 /\ x' = x + 1
Next == Act \/ (x = 3 /\ x' = 0)
Inv == x < 4
====
