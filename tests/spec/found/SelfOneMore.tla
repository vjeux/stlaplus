---- MODULE SelfOneMore ----
(* For one form of the states there are at most 24 functions of code, as in blood-tla. Which operator has none depends on the order in which they come. *)
EXTENDS Integers
VARIABLES n, m, x
\* function F24: k 0..999, i ..3 gives 0..96
\* no function F25: a function: too many of them
RECURSIVE F1(_, _), F2(_, _), F3(_, _), F4(_, _), F5(_, _), F6(_, _), F7(_, _), F8(_, _), F9(_, _), F10(_, _), F11(_, _), F12(_, _), F13(_, _), F14(_, _), F15(_, _), F16(_, _), F17(_, _), F18(_, _), F19(_, _), F20(_, _), F21(_, _), F22(_, _), F23(_, _), F24(_, _), F25(_, _)
F25(i, k) == IF i <= 0 THEN (k * 26) % 97 ELSE F25(i - 1, (k + 25) % 50)
F24(i, k) == IF i <= 0 THEN (k * 25) % 97 ELSE F24(i - 1, (k + 24) % 50)
F23(i, k) == IF i <= 0 THEN (k * 24) % 97 ELSE F23(i - 1, (k + 23) % 50)
F22(i, k) == IF i <= 0 THEN (k * 23) % 97 ELSE F22(i - 1, (k + 22) % 50)
F21(i, k) == IF i <= 0 THEN (k * 22) % 97 ELSE F21(i - 1, (k + 21) % 50)
F20(i, k) == IF i <= 0 THEN (k * 21) % 97 ELSE F20(i - 1, (k + 20) % 50)
F19(i, k) == IF i <= 0 THEN (k * 20) % 97 ELSE F19(i - 1, (k + 19) % 50)
F18(i, k) == IF i <= 0 THEN (k * 19) % 97 ELSE F18(i - 1, (k + 18) % 50)
F17(i, k) == IF i <= 0 THEN (k * 18) % 97 ELSE F17(i - 1, (k + 17) % 50)
F16(i, k) == IF i <= 0 THEN (k * 17) % 97 ELSE F16(i - 1, (k + 16) % 50)
F15(i, k) == IF i <= 0 THEN (k * 16) % 97 ELSE F15(i - 1, (k + 15) % 50)
F14(i, k) == IF i <= 0 THEN (k * 15) % 97 ELSE F14(i - 1, (k + 14) % 50)
F13(i, k) == IF i <= 0 THEN (k * 14) % 97 ELSE F13(i - 1, (k + 13) % 50)
F12(i, k) == IF i <= 0 THEN (k * 13) % 97 ELSE F12(i - 1, (k + 12) % 50)
F11(i, k) == IF i <= 0 THEN (k * 12) % 97 ELSE F11(i - 1, (k + 11) % 50)
F10(i, k) == IF i <= 0 THEN (k * 11) % 97 ELSE F10(i - 1, (k + 10) % 50)
F9(i, k) == IF i <= 0 THEN (k * 10) % 97 ELSE F9(i - 1, (k + 9) % 50)
F8(i, k) == IF i <= 0 THEN (k * 9) % 97 ELSE F8(i - 1, (k + 8) % 50)
F7(i, k) == IF i <= 0 THEN (k * 8) % 97 ELSE F7(i - 1, (k + 7) % 50)
F6(i, k) == IF i <= 0 THEN (k * 7) % 97 ELSE F6(i - 1, (k + 6) % 50)
F5(i, k) == IF i <= 0 THEN (k * 6) % 97 ELSE F5(i - 1, (k + 5) % 50)
F4(i, k) == IF i <= 0 THEN (k * 5) % 97 ELSE F4(i - 1, (k + 4) % 50)
F3(i, k) == IF i <= 0 THEN (k * 4) % 97 ELSE F3(i - 1, (k + 3) % 50)
F2(i, k) == IF i <= 0 THEN (k * 3) % 97 ELSE F2(i - 1, (k + 2) % 50)
F1(i, k) == IF i <= 0 THEN (k * 2) % 97 ELSE F1(i - 1, (k + 1) % 50)
Init == n = 0 /\ m = 1 /\ x = 0
Next == n < 40 /\ n' = n + 1 /\ m' = (m * 7 + 1) % 1000 /\ x' = (F1(m % 4, m) + F2(m % 4, m) + F3(m % 4, m) + F4(m % 4, m) + F5(m % 4, m) + F6(m % 4, m) + F7(m % 4, m) + F8(m % 4, m) + F9(m % 4, m) + F10(m % 4, m) + F11(m % 4, m) + F12(m % 4, m) + F13(m % 4, m) + F14(m % 4, m) + F15(m % 4, m) + F16(m % 4, m) + F17(m % 4, m) + F18(m % 4, m) + F19(m % 4, m) + F20(m % 4, m) + F21(m % 4, m) + F22(m % 4, m) + F23(m % 4, m) + F24(m % 4, m) + F25(m % 4, m)) % 1000
====
