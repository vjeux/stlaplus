(* Numbers and strings at their limits: every operation on every pair of values that are special in some way. *)

[@@@warning "-a"]

let ints =
  [ min_int; min_int + 1; min_int / 2; -4294967297; -4294967296; -2147483649; -2147483648; -65536; -256; -64; -63; -33; -32; -8; -7; -3; -2; -1; 0; 1; 2; 3; 7; 8; 31; 32;
    33; 62; 63; 64; 65; 127; 128; 255; 256; 65535; 65536; 2147483647; 2147483648; 4294967295; 4294967296; 1 lsl 52; 1 lsl 53; (1 lsl 53) + 1; 1 lsl 61; max_int - 1; max_int ]

let floats =
  [ nan; infinity; neg_infinity; 0.; -0.; 1.; -1.; 0.5; -0.5; 1.5; -1.5; 2.5; 0.1; 0.2; 0.3; 1. /. 3.; 3.; 7.; 10.; 100.; 1e15; 1e16; 1e17; 123456789.; 1e22; 1e23; 1e100; 1e300; 1e-5; 1e-4;
    1e-300; max_float; min_float; epsilon_float; 4.94065645841246544e-324; 2.2250738585072011e-308; 4611686018427387904.; -4611686018427387904.; 4611686018427387903.; 9223372036854775807.;
    -9223372036854775808.; 9007199254740992.; 9007199254740993.; 2147483647.; 2147483648.; -2147483648.; -2147483649.; 4294967296.; 0.9999999999999999; 1.0000000000000002; 5e-324 ]

let i32s = List.map Int32.of_int [ 0; 1; -1; 2; 7; -7; 31; 255; 65536; 2147483647; -2147483648; -2147483647; 1073741824 ]
let i64s = List.map Int64.of_int [ 0; 1; -1; 2; 7; -7; 63; 4294967296; max_int; min_int ] @ [ Int64.max_int; Int64.min_int; Int64.succ Int64.min_int ]
let nats = List.map Nativeint.of_int [ 0; 1; -1; 2; 7; -7; 63; 4294967296; max_int; min_int ] @ [ Nativeint.max_int; Nativeint.min_int ]
let strings = [ ""; "a"; "b"; "ab"; "abc"; "abd"; "a\000"; "a\000b"; "1234567"; "12345678"; "123456789"; "\255"; "\128\127"; String.make 15 'x'; String.make 16 'x'; String.make 17 'x'; "Zz"; " x "; "\n\t\"\\'" ]

let b = Buffer.create 100000
let out fmt = Printf.bprintf b fmt
let fl x = if x <> x then "nan" else Printf.sprintf "%h" x

(** What comes out, or the exception. *)
let res show f = match f () with x -> show x | exception e -> Printexc.to_string e

let pairs l f = List.iter (fun x -> List.iter (fun y -> f x y) l) l

let () =
  let r = res string_of_int in
  pairs ints (fun x y ->
      out "%d %d: %d %d %d %s %s %d %d %d " x y (x + y) (x - y) (x * y) (r (fun () -> x / y)) (r (fun () -> x mod y)) (x land y) (x lor y) (x lxor y);
      out "%d %d %d %d %b %b %b %b %b %b %d %d %b\n" (x lsl y) (x lsr y) (x asr y) (compare x y) (x = y) (x <> y) (x < y) (x <= y) (x > y) (x >= y) (min x y) (max x y) (x == y));
  List.iter
    (fun x ->
      out "%d: %d %d %d %d %d %s %d %d %d %d %d %d %d %d\n" x (-x) (lnot x) (abs x) (succ x) (pred x) (fl (float_of_int x)) (x lsl 1) (x lsr 1) (x asr 1) (x / 2) (x mod 2) (x / 7) (x mod 7) (x / -1);
      out "%d: %d %d %d %d %d %d %d %d %d %d\n" x (x lsl 62) (x lsr 62) (x asr 62) (x * 3) (x / 8) (x mod 8) (x / 1024) (x mod -8) (x / -3) (Hashtbl.hash x);
      out "%ld %Ld %nd %s %s\n" (Int32.of_int x) (Int64.of_int x) (Nativeint.of_int x) (string_of_int x) (res string_of_int (fun () -> int_of_string (string_of_int x)));
      out "[%5d|%-5d|%05d|%+d|% d|%x|%X|%#x|%o|%u|%i|%12d|%-12d|%012d|%#d]\n" x x x x x x x x x x x x x x x;
      out "%s %s %s\n" (res (Printf.sprintf "%C") (fun () -> Char.chr x)) (res string_of_int (fun () -> "abc".[x]; 1)) (res string_of_int (fun () -> [| 1; 2; 3 |].(x)));
      out "%s %s %s\n" (res string_of_int (fun () -> List.nth [ 1; 2; 3 ] x)) (res (Printf.sprintf "%S") (fun () -> String.sub "abcdef" 2 x)) (res (Printf.sprintf "%S") (fun () -> String.sub "abcdef" x 2)))
    ints

let () =
  pairs floats (fun x y ->
      out "%s %s: %s %s %s %s " (fl x) (fl y) (fl (x +. y)) (fl (x -. y)) (fl (x *. y)) (fl (x /. y));
      out "%b %b %b %b %b %b %d %s %s %b %d\n" (x = y) (x <> y) (x < y) (x <= y) (x > y) (x >= y) (compare x y) (fl (min x y)) (fl (max x y)) (Float.equal x y) (Float.compare x y);
      (* The same with values that the compiler does not know to be numbers. *)
      let p = Sys.opaque_identity (x, y) and q = Sys.opaque_identity (y, x) in
      out "%b %b %b %d %d %b\n" (p = q) (p < q) (p >= q) (compare p q) (compare [ x ] [ y ]) ([| x |] = [| y |]));
  List.iter
    (fun x ->
      out "%s: %s %s %s %s %s %s %d %s\n" (fl x) (fl (-.x)) (fl (abs_float x)) (fl (sqrt x)) (fl (floor x)) (fl (ceil x)) (string_of_float x) (Hashtbl.hash x) (fl (float_of_string (string_of_float x)));
      out "%d %d %Ld %s\n" (int_of_float x) (truncate x) (Int64.of_float x) (fl (Int64.float_of_bits (Int64.bits_of_float x)));
      out "[%f|%e|%g|%F|%h|%H|%E|%G|%.0f|%.1f|%.3f|%.10f|%.15g|%.17g|%.3e]\n" x x x x x x x x x x x x x x x;
      out "[%10.2f|%-10.2f|%010.2f|%+.2f|% .2f|%8g|%-8g|%+g|%#g]\n" x x x x x x x x x;
      let m, e = Float.frexp x in
      out "%s %d %s %s\n" (fl m) (if x = x && abs_float x <> infinity then e else 0) (match classify_float x with FP_normal -> "normal" | FP_subnormal -> "subnormal" | FP_zero -> "zero" | FP_infinite -> "infinite" | FP_nan -> "nan")
        (fl (Float.of_int (compare x 0.))))
    floats

let () =
  let r = res Int32.to_string in
  pairs i32s (fun x y ->
      out "%ld %ld: %ld %ld %ld %s %s " x y (Int32.add x y) (Int32.sub x y) (Int32.mul x y) (r (fun () -> Int32.div x y)) (r (fun () -> Int32.rem x y));
      out "%ld %ld %ld %d %b %b %b\n" (Int32.logand x y) (Int32.logor x y) (Int32.logxor x y) (compare x y) (x = y) (x < y) (x >= y));
  List.iter
    (fun x ->
      out "%ld: %ld %ld %ld %ld %d %ld|%8ld|%-8ld|%lx|%lX|%lu\n" x (Int32.neg x) (Int32.abs x) (Int32.succ x) (Int32.pred x) (Int32.to_int x) x x x x x x;
      List.iter (fun n -> out "%ld %ld %ld " (Int32.shift_left x n) (Int32.shift_right x n) (Int32.shift_right_logical x n)) [ 0; 1; 7; 30; 31 ];
      out "%Ld %s %d\n" (Int64.of_int32 x) (r (fun () -> Int32.of_string (Int32.to_string x))) (Hashtbl.hash x))
    i32s;
  let r = res Int64.to_string in
  pairs i64s (fun x y ->
      out "%Ld %Ld: %Ld %Ld %Ld %s %s " x y (Int64.add x y) (Int64.sub x y) (Int64.mul x y) (r (fun () -> Int64.div x y)) (r (fun () -> Int64.rem x y));
      out "%Ld %Ld %Ld %d %b %b %b\n" (Int64.logand x y) (Int64.logor x y) (Int64.logxor x y) (compare x y) (x = y) (x < y) (x >= y));
  List.iter
    (fun x ->
      out "%Ld: %Ld %Ld %Ld %Ld %d %ld|%25Ld|%-25Ld|%Lx|%LX|%Lu|%Lo\n" x (Int64.neg x) (Int64.abs x) (Int64.succ x) (Int64.pred x) (Int64.to_int x) (Int64.to_int32 x) x x x x x x;
      List.iter (fun n -> out "%Ld %Ld %Ld " (Int64.shift_left x n) (Int64.shift_right x n) (Int64.shift_right_logical x n)) [ 0; 1; 7; 31; 32; 62; 63 ];
      out "%s %s %d\n" (fl (Int64.to_float x)) (r (fun () -> Int64.of_string (Int64.to_string x))) (Hashtbl.hash x))
    i64s;
  let r = res Nativeint.to_string in
  pairs nats (fun x y -> out "%nd %nd: %nd %nd %nd %s %s %d\n" x y (Nativeint.add x y) (Nativeint.sub x y) (Nativeint.mul x y) (r (fun () -> Nativeint.div x y)) (r (fun () -> Nativeint.rem x y)) (compare x y));
  List.iter (fun x -> out "%nd: %nd %nd %nx %nu %d %s %d\n" x (Nativeint.neg x) (Nativeint.lognot x) x x (Nativeint.to_int x) (r (fun () -> Nativeint.of_string (Nativeint.to_string x))) (Hashtbl.hash x)) nats

let () =
  pairs strings (fun x y ->
      out "%S %S: %d %b %b %b %b %b %b %S %b %b %b\n" x y (compare x y) (x = y) (x <> y) (x < y) (x <= y) (x > y) (x >= y) (x ^ y) (String.starts_with ~prefix:x y) (String.ends_with ~suffix:x y) (String.equal x y);
      out "%d %d %b\n" (compare (Bytes.of_string x) (Bytes.of_string y)) (compare [ x ] [ y ]) ((x, 1) = (y, 1)));
  List.iter
    (fun x ->
      out "%S %d %d %S %S %S %S %S [%s|%10s|%-10s|%3s]\n" x (String.length x) (Hashtbl.hash x) (String.uppercase_ascii x) (String.capitalize_ascii x) (String.escaped x) (String.trim x) (String.concat "," [ x; x; "" ]) x x x x;
      for i = -1 to String.length x + 1 do
        out "%s %s %s %s " (res (Printf.sprintf "%C") (fun () -> x.[i])) (res (Printf.sprintf "%S") (fun () -> String.sub x i 0)) (res (Printf.sprintf "%S") (fun () -> String.sub x 0 i)) (res string_of_int (fun () -> String.index_from x i 'x'));
        out "%s %s %s\n" (res Int32.to_string (fun () -> String.get_int32_le x i)) (res Int64.to_string (fun () -> String.get_int64_be x i)) (res string_of_int (fun () -> String.get_uint16_le x i))
      done)
    strings

(* Texts as numbers. *)
let () =
  List.iter
    (fun s ->
      out "%S: %s %s %s %s %s %s\n" s (res string_of_int (fun () -> int_of_string s)) (res Int32.to_string (fun () -> Int32.of_string s)) (res Int64.to_string (fun () -> Int64.of_string s))
        (res Nativeint.to_string (fun () -> Nativeint.of_string s)) (res fl (fun () -> float_of_string s)) (res string_of_bool (fun () -> bool_of_string s)))
    [ ""; "0"; "-0"; "+1"; "1"; "-1"; " 1"; "1 "; "0x"; "0x1F"; "0X1f"; "-0x1f"; "0b101"; "0B2"; "0o17"; "0o8"; "0u123"; "0u"; "1_000"; "_1"; "1_"; "4611686018427387903"; "4611686018427387904"; "-4611686018427387904";
      "-4611686018427387905"; "0x7fffffffffffffff"; "0xffffffffffffffff"; "0x10000000000000000"; "0u9223372036854775807"; "0u18446744073709551615"; "0u18446744073709551616"; "2147483647"; "2147483648";
      "-2147483648"; "-2147483649"; "0xffffffff"; "0x100000000"; "9223372036854775807"; "9223372036854775808"; "-9223372036854775808"; "true"; "false"; "nan"; "inf"; "-inf"; "infinity"; "NaN"; "1."; ".5"; "1.5"; "1e5"; "1e";
      "1e+5"; "1E-5"; "1e400"; "1e-400"; "0x1.8p3"; "0x1.8"; "0x.8"; "0x1p-1074"; "0x1p-1075"; "0x1.fffffffffffffp1023"; "1_0.5_0"; "--1"; "1-"; "1.2.3"; "a"; "0xg"; "\0001"; "1\000"; "99999999999999999999999"; "1e23"; "8.5"; "1.7976931348623159e308";
      "2.4703282292062327e-324"; "2.4703282292062328e-324"; "0.1e1_0" ]

(* What a collection of values looks like to `compare` and `hash`. *)
let () =
  let tag n x = n, Obj.repr x in
  let l =
    [ tag "0" 0; tag "1" 1; tag "-1" (-1); tag "()" (); tag "None" None; tag "Some 0" (Some 0); tag "Some 1" (Some 1); tag "[]" []; tag "[0]" [ 0 ]; tag "[0;1]" [ 0; 1 ]; tag "(0,0)" (0, 0); tag "(0,1)" (0, 1);
      tag "1.5" 1.5; tag "-1.5" (-1.5); tag "nan" nan; tag "a" "a"; tag "b" "b"; tag "1l" 1l; tag "2l" 2l; tag "1L" 1L; tag "1n" 1n; tag "[|1.;2.|]" [| 1.; 2. |]; tag "[|1.;nan|]" [| 1.; nan |]; tag "[||]" [||]; tag "[|0;0|]" [| 0; 0 |];
      tag "f" (fun x -> x); tag "ref 1" (ref 1); tag "Ok 1" (Ok 1); tag "Error 1" (Error 1); tag "lazy" (lazy 1); tag "forced" (Lazy.from_val 1); tag "Not_found" Not_found; tag "Failure" (Failure "a"); tag "`A" `A; tag "`B 1" (`B 1);
      tag "long" (List.init 50 Fun.id); tag "nested" [ [ [ 1 ] ]; []; [ []; [ 2 ] ] ] ]
  in
  List.iter
    (fun (n, x) ->
      (* The hash of a function depends on where its code lies. *)
      if n <> "f" then out "%s: %s\n" n (res string_of_int (fun () -> Hashtbl.hash x));
      List.iter (fun (m, y) -> out "%s %s: %s %s %s\n" n m (res string_of_int (fun () -> compare x y)) (res string_of_bool (fun () -> x = y)) (res string_of_bool (fun () -> x < y))) l)
    l

let () = print_string (Buffer.contents b)
