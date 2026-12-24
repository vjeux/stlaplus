(* The primitives of the compiler and the C functions of the runtime, as operations on Blood values. *)

open Ir

let op ?(prec = 10) ?(eff = pure) name text args res = { name; text; prec; args; res; oeff = eff }
let looks = { pure with vm = true }
let reads = { pure with vm = true; rd = true }
let writes = { pure with vm = true; wr = true }
let allocs = { pure with vm = true; gc = true }
let fails e = { e with fail = true }
let app ?loc o args =
  if List.length o.args <> List.length args then failwith (Printf.sprintf "%s has %d operands" o.name (List.length args));
  mk ?loc o.res (Op (o, List.map2 coerce o.args args))

(* Precedences, as in Blood: 9 unary, 8 [* / %], 7 [+ -], 6 [<< >>], 5 [&], 4 [^], 3 [|], 2 [< <= > >=], 1 [== !=], 0 [&&], -1 [||]. *)

(** The places that the names of fields stand for. *)
let positions : (string, int) Hashtbl.t = Hashtbl.create 1000

let field ?(mut = false) ?name i x =
  Option.iter (fun n -> if Option.value ~default:i (Hashtbl.find_opt positions n) <> i then failwith ("two places are called " ^ n) else Hashtbl.replace positions n i) name;
  let n = match name with Some n -> n | None -> string_of_int i in
  app (op ~eff:(if mut then reads else looks) "field" (Printf.sprintf "vm.f(%%0, %s)" n) [ V ] V) [ x ]

let set_field ?loc ?name i x v =
  let n = match name with Some n -> n | None -> string_of_int i in
  match v.r with
  | I | B | U -> app ?loc (op ~eff:writes "setfield" (Printf.sprintf "vm.seti(%%0, %s, %%1)" n) [ V; V ] U) [ x; v ]
  | _ -> app ?loc (op ~eff:writes "setfield" (Printf.sprintf "vm.set(%%0, %s, %%1)" n) [ V; V ] U) [ x; v ]

let not_ = op ~prec:9 "not" "!%0" [ B ] B
let same = op ~prec:1 "same" "%0 == %1" [ V; V ] B
let differ = op ~prec:1 "differ" "%0 != %1" [ V; V ] B
let eq_int = op ~prec:1 "eqint" "%0 == %1" [ I; I ] B
let eq_bool = op ~prec:1 "eqbool" "%0 == %1" [ B; B ] B
let cmp_int name t = op ~prec:2 name ("%0 " ^ t ^ " %1") [ I; I ] B

let infix name t prec = op ~prec name ("%0 " ^ t ^ " %1") [ I; I ] I

(* Operations whose text does not depend on types. *)
let table : (string, op) Hashtbl.t =
  let h = Hashtbl.create 300 in
  let add n o = Hashtbl.replace h n o in
  add "%boolnot" not_;
  add "%negint" (op ~prec:9 "negint" "-%0" [ I ] I);
  add "%succint" (op ~prec:7 "succint" "%0 + 1" [ I ] I);
  add "%predint" (op ~prec:7 "predint" "%0 - 1" [ I ] I);
  add "%addint" (infix "addint" "+" 7);
  add "%subint" (infix "subint" "-" 7);
  add "%mulint" (infix "mulint" "*" 8);
  add "%divint" (op ~eff:(fails pure) "divint" "V.div(%0, %1)" [ I; I ] I);
  add "%modint" (op ~eff:(fails pure) "modint" "V.rem(%0, %1)" [ I; I ] I);
  add "%andint" (infix "andint" "&" 5);
  add "%orint" (infix "orint" "|" 3);
  add "%xorint" (infix "xorint" "^" 4);
  add "%lslint" (op "lslint" "V.lsl(%0, %1)" [ I; I ] I);
  add "%lsrint" (op "lsrint" "V.lsr(%0, %1)" [ I; I ] I);
  add "%asrint" (op "asrint" "V.asr(%0, %1)" [ I; I ] I);
  add "%ltint" (cmp_int "ltint" "<");
  add "%leint" (cmp_int "leint" "<=");
  add "%gtint" (cmp_int "gtint" ">");
  add "%geint" (cmp_int "geint" ">=");
  add "%incr" (op ~eff:{ writes with rd = true } "incr" "vm.incr(%0, 1)" [ V ] U);
  add "%decr" (op ~eff:{ writes with rd = true } "decr" "vm.incr(%0, -1)" [ V ] U);
  add "%intoffloat" (op "intoffloat" "V.trunc(%0)" [ F ] I);
  add "%floatofint" (op "floatofint" "%0.to_f64()" [ I ] F);
  add "%negfloat" (op ~prec:9 "negfloat" "-%0" [ F ] F);
  add "%absfloat" (op "absfloat" "%0.abs()" [ F ] F);
  List.iter (fun (n, t, p) -> add n (op ~prec:p n ("%0 " ^ t ^ " %1") [ F; F ] F)) [ "%addfloat", "+", 7; "%subfloat", "-", 7; "%mulfloat", "*", 8; "%divfloat", "/", 8 ];
  List.iter
    (fun (n, t, p) -> add n (op ~prec:p n ("%0 " ^ t ^ " %1") [ F; F ] B))
    [ "%eqfloat", "==", 1; "%noteqfloat", "!=", 1; "%ltfloat", "<", 2; "%lefloat", "<=", 2; "%gtfloat", ">", 2; "%gefloat", ">=", 2 ];
  List.iter (fun n -> add n (op ~eff:looks "strlen" "vm.len(%0)" [ V ] I)) [ "%string_length"; "%bytes_length" ];
  add "%string_safe_get" (op ~eff:(fails looks) "sget" "vm.char_at(%0, %1)" [ V; I ] I);
  add "%bytes_safe_get" (op ~eff:(fails reads) "bget" "vm.char_at(%0, %1)" [ V; I ] I);
  add "%string_unsafe_get" (op ~eff:looks "sgetu" "vm.byte(%0, %1)" [ V; I ] I);
  add "%bytes_unsafe_get" (op ~eff:reads "bgetu" "vm.byte(%0, %1)" [ V; I ] I);
  List.iter (fun n -> add n (op ~eff:(fails writes) "bset" "vm.set_char(%0, %1, %2)" [ V; I; I ] U)) [ "%string_safe_set"; "%bytes_safe_set" ];
  List.iter (fun n -> add n (op ~eff:writes "bsetu" "vm.set_byte(%0, %1, %2)" [ V; I; I ] U)) [ "%string_unsafe_set"; "%bytes_unsafe_set" ];
  List.iter
    (fun (k, m) ->
      let e = if k = "string" then looks else reads in
      List.iter
        (fun (w, r) ->
          let al e = if r = V then { e with gc = true } else e in
          let sp = if r = V then ", sp" else "" in
          add (Printf.sprintf "%%caml_%s_get%s" k w) (op ~eff:(fails (al e)) ("get" ^ w) (Printf.sprintf "vm.%s%s(%%0, %%1%s)" m w sp) [ V; I ] r);
          add (Printf.sprintf "%%caml_%s_get%su" k w) (op ~eff:(fails (al e)) ("get" ^ w) (Printf.sprintf "vm.%s%s(%%0, %%1%s)" m w sp) [ V; I ] r);
          add (Printf.sprintf "%%caml_%s_set%s" k w) (op ~eff:(fails writes) ("set" ^ w) (Printf.sprintf "vm.put%s(%%0, %%1, %%2)" w) [ V; I; r ] U);
          add (Printf.sprintf "%%caml_%s_set%su" k w) (op ~eff:(fails writes) ("set" ^ w) (Printf.sprintf "vm.put%s(%%0, %%1, %%2)" w) [ V; I; r ] U))
        [ "16", I; "32", V; "64", V ])
    [ "string", "get"; "bytes", "get" ];
  add "%obj_size" (op ~eff:looks "objsize" "vm.size(%0)" [ V ] I);
  add "%obj_is_int" (op "isint" "%0.is_int()" [ V ] B);
  add "%floatarray_length" (op ~eff:looks "falen" "vm.size(%0)" [ V ] I);
  add "%floatarray_safe_get" (op ~eff:(fails reads) "faget" "vm.float_at(%0, %1)" [ V; I ] F);
  add "%floatarray_unsafe_get" (op ~eff:reads "fagetu" "vm.fget(%0, %1)" [ V; I ] F);
  add "%floatarray_safe_set" (op ~eff:(fails writes) "faset" "vm.set_float(%0, %1, %2)" [ V; I; F ] U);
  add "%floatarray_unsafe_set" (op ~eff:writes "fasetu" "vm.fset(%0, %1, %2)" [ V; I; F ] U);
  (* Boxed integers. *)
  List.iter
    (fun t ->
      let two n = add (Printf.sprintf "%%%s_%s" t n) (op ~eff:allocs (t ^ n) (Printf.sprintf "vm.%s_%s(%%0, %%1, sp)" t n) [ V; V ] V) in
      List.iter two [ "add"; "sub"; "mul"; "and"; "or"; "xor" ];
      List.iter (fun n -> add (Printf.sprintf "%%%s_%s" t n) (op ~eff:(fails allocs) (t ^ n) (Printf.sprintf "vm.%s_%s(%%0, %%1, sp)" t n) [ V; V ] V)) [ "div"; "mod" ];
      List.iter (fun n -> add (Printf.sprintf "%%%s_%s" t n) (op ~eff:allocs (t ^ n) (Printf.sprintf "vm.%s_%s(%%0, %%1, sp)" t n) [ V; I ] V)) [ "lsl"; "lsr"; "asr" ];
      add (Printf.sprintf "%%%s_neg" t) (op ~eff:allocs (t ^ "neg") (Printf.sprintf "vm.%s_neg(%%0, sp)" t) [ V ] V);
      add (Printf.sprintf "%%%s_of_int" t) (op ~eff:allocs (t ^ "of_int") (Printf.sprintf "vm.%s(%%0, sp)" t) [ I ] V);
      add (Printf.sprintf "%%%s_to_int" t) (op ~eff:looks (t ^ "to_int") "V.wrap(%0.j(vm))" [ V ] I))
    [ "int32"; "int64"; "nativeint" ];
  List.iter
    (fun (n, t) -> add n (op ~eff:allocs n (Printf.sprintf "vm.%s(%%0.j(vm), sp)" t) [ V ] V))
    [ "%nativeint_of_int32", "nativeint"; "%nativeint_to_int32", "int32"; "%int64_of_int32", "int64"; "%int64_to_int32", "int32"; "%int64_of_nativeint", "int64"; "%int64_to_nativeint", "nativeint" ];
  add "%bswap16" (op "bswap16" "V.bswap16(%0)" [ I ] I);
  add "%bswap_int32" (op ~eff:allocs "bswap32" "vm.bswap32(%0, sp)" [ V ] V);
  add "%bswap_int64" (op ~eff:allocs "bswap64" "vm.bswap64(%0, sp)" [ V ] V);
  (* One thread, so these are plain accesses. *)
  add "%atomic_load" (op ~eff:reads "aload" "vm.f(%0, 0)" [ V ] V);
  add "%atomic_exchange" (op ~eff:{ writes with rd = true } "axchg" "vm.exchange(%0, 0, %1)" [ V; V ] V);
  add "%atomic_cas" (op ~eff:{ writes with rd = true } "acas" "vm.cas(%0, 0, %1, %2)" [ V; V; V ] B);
  add "%atomic_fetch_add" (op ~eff:{ writes with rd = true } "afaa" "vm.fetch_add(%0, 0, %1)" [ V; I ] I);
  add "%atomic_load_field" (op ~eff:reads "aloadf" "vm.get(%0, %1)" [ V; I ] V);
  add "%atomic_exchange_field" (op ~eff:{ writes with rd = true } "axchgf" "vm.exchange(%0, %1, %2)" [ V; I; V ] V);
  add "%atomic_cas_field" (op ~eff:{ writes with rd = true } "acasf" "vm.cas(%0, %1, %2, %3)" [ V; I; V; V ] B);
  add "%atomic_fetch_add_field" (op ~eff:{ writes with rd = true } "afaaf" "vm.fetch_add(%0, %1, %2)" [ V; I; I ] I);
  add "%opaque" (op "opaque" "%0" [ V ] V);
  add "%caml_ba_unsafe_ref_1" (op ~eff:{ reads with gc = true } "baget" "vm.big_get(%0, %1, sp)" [ V; I ] V);
  add "%caml_ba_unsafe_set_1" (op ~eff:writes "baset" "vm.big_set(%0, %1, %2)" [ V; I; V ] U);
  add "%caml_ba_ref_1" (op ~eff:(fails { reads with gc = true }) "baget" "vm.big_at(%0, %1, sp)" [ V; I ] V);
  add "%caml_ba_set_1" (op ~eff:(fails writes) "baset" "vm.big_put(%0, %1, %2)" [ V; I; V ] U);
  add "%caml_ba_dim_1" (op ~eff:looks "badim" "vm.big_size(%0)" [ V ] I);
  add "%dls_get" (op ~eff:reads "dls" "V { v: vm.ld(G_DLS) }" [ U ] V);
  add "%poll" (op "poll" "UNIT" [] V);
  add "%perform" (op ~eff:any "perform" "caml_perform(%0, vm, sp)" [ V ] V);
  add "%runstack" (op ~eff:any "runstack" "caml_runstack(%0, %1, %2, vm, sp)" [ V; V; V ] V);
  add "%resume" (op ~eff:any "resume" "caml_resume(%0, %1, %2, %3, vm, sp)" [ V; V; V; V ] V);
  add "%reperform" (op ~eff:any "reperform" "caml_reperform(%0, %1, %2, vm, sp)" [ V; V; V ] V);
  h

(* The C functions, found in the Blood files of the runtime: their parameters say what they need. *)

let externs : (string, op) Hashtbl.t = Hashtbl.create 300
let missing : (string, unit) Hashtbl.t = Hashtbl.create 10

let repr_of_blood t =
  match String.trim t with
  | "i64" -> I | "bool" -> B | "f64" -> F | "V" -> V | "()" | "" -> U
  | t -> failwith ("type in the runtime: " ^ t)

let starts s p = String.length s >= String.length p && String.sub s 0 (String.length p) = p

let find_from s sub i =
  let n = String.length s and m = String.length sub in
  let rec go i = if i + m > n then -1 else if String.sub s i m = sub then i else go (i + 1) in
  go i

(** Names of functions of the runtime that belong to no type. Blood prefers them to a function of the type that a call stands in, so
    such a call needs the type. (Up to Blood 0.0.19 that was not so for functions in other files of the namespace without a name.) *)
let plain : (string, unit) Hashtbl.t = Hashtbl.create 300

let note_plain l =
  let l = String.trim l in
  let i = if starts l "//" then -1 else if starts l "fn " then 3 else match find_from l " fn " 0 with -1 -> -1 | i -> i + 4 in
  if i >= 0 then begin
    let j = ref i in
    while !j < String.length l && Names.is_word l.[!j] do incr j done;
    if !j < String.length l && (l.[!j] = '(' || l.[!j] = '<') then Hashtbl.replace plain (String.sub l i (!j - i)) ()
  end

(** Reads the signatures of the functions called [caml_...] or [unix_...] in one file of the runtime. *)
let read_runtime file =
  let ic = open_in_bin file in
  let before = ref "" in
  (try
     while true do
       let l = input_line ic in
       note_plain l;
       let i = find_from l "pub fn " 0 in
       if i >= 0 && String.length l > 0 && l.[0] <> ' ' && l.[0] <> '/' then begin
         let j = String.index_from l (i + 7) '(' in
         let name = String.sub l (i + 7) (j - i - 7) in
         if List.exists (starts name) [ "caml_"; "camlzip_"; "re_"; "sysconf_"; "eio_"; "ocaml_"; "bigstringaf_" ] then begin
           let k = String.index_from l j ')' in
           let ps = String.split_on_char ',' (String.sub l (j + 1) (k - j - 1)) |> List.map String.trim |> List.filter (( <> ) "") in
           let ps = List.map (fun p -> match String.index_opt p ':' with Some c -> String.trim (String.sub p 0 c), String.sub p (c + 1) (String.length p - c - 1) | None -> failwith (file ^ ": " ^ l)) ps in
           let rest = String.sub l (k + 1) (String.length l - k - 1) in
           let rest = String.sub rest 0 (match String.index_opt rest '{' with Some _ when find_from rest "needs" 0 >= 0 || find_from rest "fails" 0 >= 0 -> String.length rest | Some i -> i | None -> String.length rest) in
           let ret =
             if starts (String.trim rest) "->" then
               let r = String.trim rest in
               let r = String.sub r 2 (String.length r - 2) in
               let cut = List.fold_left (fun n w -> let i = find_from r w 0 in if i >= 0 then min i n else n) (String.length r) [ "needs"; "fails"; "{" ] in
               repr_of_blood (String.sub r 0 cut)
             else U
           in
           let has n = List.mem_assoc n ps in
           let kind = String.trim !before in
           let eff =
             { gc = has "sp"; fail = find_from rest "fails {" 0 >= 0; os = find_from rest "needs {" 0 >= 0; vm = has "vm"; rd = kind <> "// pure"; wr = kind <> "// pure" && kind <> "// reads" }
           in
           let args = List.filter (fun (n, _) -> n <> "vm" && n <> "sp") ps in
           let text =
             name ^ "(" ^ String.concat ", " (List.mapi (fun i _ -> "%" ^ string_of_int i) args @ (if has "vm" then [ "vm" ] else []) @ if has "sp" then [ "sp" ] else []) ^ ")"
           in
           Hashtbl.replace externs name (op ~eff name text (List.map (fun (_, t) -> repr_of_blood t) args) ret)
         end
       end;
       before := l
     done
   with End_of_file -> ());
  close_in ic

let extern name nargs =
  match Hashtbl.find_opt externs name with
  | Some o -> o
  | None ->
      Hashtbl.replace missing name ();
      op ~eff:any "absent" (Printf.sprintf "vm.absent(\"%s\", [%s])" name (String.concat ", " (List.init nargs (fun i -> "%" ^ string_of_int i)))) (List.init nargs (fun _ -> V)) V
