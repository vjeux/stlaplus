---- MODULE SelfInside ----
(* Each operator uses the next one. At most 11 functions of code are written inside of each other, as in blood-tla: so F11 has one, and F12 is worked out by TLC's evaluator. *)
EXTENDS Integers
VARIABLES n, m, x
\* no function F12: a function: too many of them
\* function F1: k 0..999, i ..3 gives any
RECURSIVE F1(_, _), F2(_, _), F3(_, _), F4(_, _), F5(_, _), F6(_, _), F7(_, _), F8(_, _), F9(_, _), F10(_, _), F11(_, _), F12(_, _)
F12(i, k) == IF i <= 0 THEN (k * 13) % 97 ELSE F12(i - 1, (k + 12) % 50)
F11(i, k) == IF i <= 0 THEN F12(k % 3, k + 11) ELSE F11(i - 1, (k + 11) % 50)
F10(i, k) == IF i <= 0 THEN F11(k % 3, k + 10) ELSE F10(i - 1, (k + 10) % 50)
F9(i, k) == IF i <= 0 THEN F10(k % 3, k + 9) ELSE F9(i - 1, (k + 9) % 50)
F8(i, k) == IF i <= 0 THEN F9(k % 3, k + 8) ELSE F8(i - 1, (k + 8) % 50)
F7(i, k) == IF i <= 0 THEN F8(k % 3, k + 7) ELSE F7(i - 1, (k + 7) % 50)
F6(i, k) == IF i <= 0 THEN F7(k % 3, k + 6) ELSE F6(i - 1, (k + 6) % 50)
F5(i, k) == IF i <= 0 THEN F6(k % 3, k + 5) ELSE F5(i - 1, (k + 5) % 50)
F4(i, k) == IF i <= 0 THEN F5(k % 3, k + 4) ELSE F4(i - 1, (k + 4) % 50)
F3(i, k) == IF i <= 0 THEN F4(k % 3, k + 3) ELSE F3(i - 1, (k + 3) % 50)
F2(i, k) == IF i <= 0 THEN F3(k % 3, k + 2) ELSE F2(i - 1, (k + 2) % 50)
F1(i, k) == IF i <= 0 THEN F2(k % 3, k + 1) ELSE F1(i - 1, (k + 1) % 50)
Init == n = 0 /\ m = 1 /\ x = 0
Next == n < 40 /\ n' = n + 1 /\ m' = (m * 7 + 1) % 1000 /\ x' = (F1(m % 4, m)) % 1000
====
