---- MODULE FormsOfCalls ----
\* form of x: 0..5
\* Each of these operators uses the one before it twice, and before the search nobody knows which of the two ways counts. So the analysis has to look at both. If it did not remember what a call gives, it would take twice the work for each operator more:
\* it would come to its limit here, and x would have no form.
EXTENDS Integers
VARIABLES x
D0(y) == y % 6
D1(y) == IF y % 2 = 0 THEN D0(y) ELSE D0(y)
D2(y) == IF y % 2 = 0 THEN D1(y) ELSE D1(y)
D3(y) == IF y % 2 = 0 THEN D2(y) ELSE D2(y)
D4(y) == IF y % 2 = 0 THEN D3(y) ELSE D3(y)
D5(y) == IF y % 2 = 0 THEN D4(y) ELSE D4(y)
D6(y) == IF y % 2 = 0 THEN D5(y) ELSE D5(y)
D7(y) == IF y % 2 = 0 THEN D6(y) ELSE D6(y)
D8(y) == IF y % 2 = 0 THEN D7(y) ELSE D7(y)
D9(y) == IF y % 2 = 0 THEN D8(y) ELSE D8(y)
D10(y) == IF y % 2 = 0 THEN D9(y) ELSE D9(y)
D11(y) == IF y % 2 = 0 THEN D10(y) ELSE D10(y)
D12(y) == IF y % 2 = 0 THEN D11(y) ELSE D11(y)
D13(y) == IF y % 2 = 0 THEN D12(y) ELSE D12(y)
D14(y) == IF y % 2 = 0 THEN D13(y) ELSE D13(y)
D15(y) == IF y % 2 = 0 THEN D14(y) ELSE D14(y)
D16(y) == IF y % 2 = 0 THEN D15(y) ELSE D15(y)
D17(y) == IF y % 2 = 0 THEN D16(y) ELSE D16(y)
D18(y) == IF y % 2 = 0 THEN D17(y) ELSE D17(y)
D19(y) == IF y % 2 = 0 THEN D18(y) ELSE D18(y)
D20(y) == IF y % 2 = 0 THEN D19(y) ELSE D19(y)
Init == x = 0
Next == x' = D20(x + 1)
====
