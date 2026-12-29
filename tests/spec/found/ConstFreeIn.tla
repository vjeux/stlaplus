---- MODULE ConstFreeIn ----
EXTENDS Integers, TLC
Base == Print("base of the instance", 3)
Draw == RandomElement(1..1000)
Helper(a) == IF a > 100 THEN 0 ELSE a + Base
Drawn(a) == IF a > 100 THEN 0 ELSE a + Draw
Own == Helper(5)
====
