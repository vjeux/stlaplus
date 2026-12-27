---- MODULE OverflowTested ----
(* A product is tested for 32 bits directly behind the place where it is worked out, and only behind that test its register has a number of 32 bits. The interpreter for the same code (machine=2) compares each number with what is known of it, and it must
   not take the product itself for a mistake. In the end TLC reports the overflow. *)
EXTENDS Integers
VARIABLES n, x
RECURSIVE F(_, _)
F(i, v) == IF i = 0 THEN v ELSE F(i - 1, [v EXCEPT !.a = (IF @ > 29 THEN @ - 2 ELSE @ + 9), !.a = @ * 3])
Init == n = 0 /\ x = 0
Next == n < 40 /\ n' = n + 1 /\ x' = F(n, [a |-> n % 7, b |-> 0 - n]).a % 1000
====
