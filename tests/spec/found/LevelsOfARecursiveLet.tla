---- MODULE LevelsOfARecursiveLet ----
(* A recursive name of a LET takes a parameter from outside. SANY works out its level twice, and everybody in such a section gets what one of them needs: the constant one, too. *)
EXTENDS Naturals
VARIABLE x
Sum(n) ==
  LET RECURSIVE down(_)
      also(a) == a
      down(k) == IF k = 0 THEN n ELSE k + also(down(k - 1))
  IN down(n)
RECURSIVE Steps(_)
Between(a) == a + 1
Steps(k) == IF k = 0 THEN x ELSE Between(Steps(k - 1))
Init == x = 0
Next == x < 4 /\ x' = Between(x)
Inv == Steps(Sum(1)) = x + 2
Act == [][Steps(1)' = Steps(1) + 1]_x
====
