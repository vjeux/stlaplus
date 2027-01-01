---- MODULE LevelsOfACopy ----
\* tlc: -Dstla.levels.check=true
(* Turn hands its three operators round. SANY goes through its body twice: then it knows that P and Q get `a`, but not yet that S does. A copy of Turn that an INSTANCE makes has the same body, and SANY doesn't go through that
   again. Whoever does finds out more about it than SANY. With this option, both ways to find out levels have to say the same. *)
EXTENDS Naturals
VARIABLE x
K == INSTANCE LevelsOfACopyA
Same(n) == n
More(n) == n + 1
Init == x = 0
Next == x < 4 /\ x' = x + 1
Inv == K!Turn(Same, More, LAMBDA n : n + 2, x) = x % 3
====
