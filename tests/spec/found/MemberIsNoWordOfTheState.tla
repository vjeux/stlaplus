---- MODULE MemberIsNoWordOfTheState ----
\* compiler: -Dstla.compile.copied=0
\* One code stands for all members of 0..7, and a word behind those of the state says which one it is. The action asks for f[z] only for i < y, and there is no such member for y = 0. The property asks for it where a' < y, and that is so for y = 0, too: f[9] fails.
EXTENDS Integers
VARIABLES a, y, z
vars == <<a, y, z>>
f == <<3, 1, 2>>
Init == a = 0 /\ y = 5 /\ z = 1
Take(i) == (i < y => f[z] > 0) /\ a < 30 /\ a' = a + 10 /\ y' = (IF a = 20 THEN 0 ELSE y) /\ z' = (IF a = 20 THEN 9 ELSE z)
Last == a = 30 /\ a' = 0 - 50 /\ y' = y /\ z' = z
Next == (\E i \in 0..7 : Take(i)) \/ Last
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Prop == []<><<(a' < y => f[z] > 0) /\ Last>>_vars
====
