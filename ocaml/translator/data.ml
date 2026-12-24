(* Data that exists before the program starts: strings, constant blocks, closures of functions without free variables,
   exceptions. The translator gives each a place in the heap; the runtime fills the places from a text when it starts. *)

open Ir

(** The first free word. What is below belongs to the runtime, see [heap.blood]. *)
let next = ref 1024

(** Equal constants of one compilation unit are the same object, as the native compiler has it. *)
let places : (string * const, int) Hashtbl.t = Hashtbl.create 5000

let text = Buffer.create 100000

(** Numbers of the exceptions that OCaml itself defines (typing/predef.ml, lambda/runtimedef.ml). *)
let numbers : (string, int) Hashtbl.t = Hashtbl.create 20

(** Bytes that cannot stand in a Blood literal are written as [~] and two digits. *)
let escape s =
  let b = Buffer.create (String.length s) in
  String.iter (fun c -> if c < ' ' || c > '~' || c = '~' then Buffer.add_string b (Printf.sprintf "~%02x" (Char.code c)) else Buffer.add_char b c) s;
  Buffer.contents b

let string_words s = (String.length s / 8) + 1

(** A constant as the word that stands for it. *)
let rec value unit_ (c : const) : string =
  match c with
  | Cint n -> Printf.sprintf "%Lu" (Int64.add (Int64.mul 2L (Int64.of_int n)) 1L)
  | _ -> string_of_int (2 * place unit_ c)

(** The same for the table. *)
and entry unit_ c = match c with Cint n -> string_of_int n | _ -> "@" ^ string_of_int (place unit_ c)

(** Index of the first field. *)
and place unit_ c = if c = Cblock (0, []) then 101 (* V.ATOM *) else
  let key = match c with Cfn f -> "", Cint (-f.fid - 1) | Cexn d -> "", Cstr ("exception " ^ d.xname) | c -> unit_, c in
  match Hashtbl.find_opt places key with
  | Some p -> p
  | None ->
      let alloc words line =
        let p = !next + 1 in
        next := p + words;
        Buffer.add_string text line;
        Buffer.add_char text '\n';
        Hashtbl.replace places key p;
        p
      in
      (match c with
      | Cint _ -> assert false
      | Cstr s -> alloc (string_words s) ("s" ^ escape s)
      | Cblock (tag, l) ->
          let vs = List.map (entry unit_) l in
          alloc (List.length l) (Printf.sprintf "b%d%s" tag (String.concat "" (List.map (( ^ ) " ") vs)))
      | Cfloat s -> alloc 1 (Printf.sprintf "f%Lx" (Int64.bits_of_float (float_of_string s)))
      | Cfloats l -> alloc (List.length l) ("d" ^ String.concat " " (List.map (fun s -> Printf.sprintf "%Lx" (Int64.bits_of_float (float_of_string s))) l))
      | Cint32 n -> alloc 2 (Printf.sprintf "i1 %ld" n)
      | Cint64 n -> alloc 2 (Printf.sprintf "i2 %Ld" n)
      | Cnative n -> alloc 2 (Printf.sprintf "i3 %nd" n)
      | Cfn f -> alloc 1 (Printf.sprintf "c%d" f.code)
      | Cexn d ->
          let n = entry "" (Cstr d.xtext) in
          let id = try Hashtbl.find numbers d.xname with Not_found -> 0 in
          alloc 2 (Printf.sprintf "x%s %d" n id))

(** A text for the reader. *)
let rec describe c =
  match c with
  | Cint n -> string_of_int n
  | Cstr s -> Printf.sprintf "%S" s
  | Cblock (0, [ a; b ]) when is_list b -> "[" ^ String.concat "; " (List.map describe (a :: elements b)) ^ "]"
  | Cblock (0, l) -> "(" ^ String.concat ", " (List.map describe l) ^ ")"
  | Cblock (t, l) -> Printf.sprintf "%d(%s)" t (String.concat ", " (List.map describe l))
  | Cfloat s -> s
  | Cfloats l -> "[|" ^ String.concat "; " l ^ "|]"
  | Cint32 n -> Printf.sprintf "%ldl" n
  | Cint64 n -> Printf.sprintf "%LdL" n
  | Cnative n -> Printf.sprintf "%ndn" n
  | Cfn f -> f.fname
  | Cexn d -> d.xname

and is_list = function Cint 0 -> true | Cblock (0, [ _; b ]) -> is_list b | _ -> false
and elements = function Cblock (0, [ a; b ]) -> a :: elements b | _ -> []

let short s = if String.length s > 60 then String.sub s 0 57 ^ "..." else s
let printable s = String.for_all (fun c -> (c >= ' ' && c < '\127') || c = '\n' || c = '\t') s

let predefined =
  [ "Out_of_memory"; "Sys_error"; "Failure"; "Invalid_argument"; "End_of_file"; "Division_by_zero"; "Not_found"; "Match_failure"; "Stack_overflow"; "Sys_blocked_io"; "Assert_failure"; "Undefined_recursive_module" ]

let predefined_exn n = Cexn { xname = n; xtext = n; xunit = "" }

(** Exceptions that the runtime raises where it cannot allocate. *)
let ready = [ "INDEX_OUT_OF_BOUNDS", "index out of bounds"; "COMPARE_ABSTRACT", "compare: abstract value"; "COMPARE_FUNCTIONAL", "compare: functional value"; "BIGARRAY_BLIT", "Bigarray.blit: dimension mismatch" ]

let constants () =
  List.iteri (fun i n -> Hashtbl.replace numbers n (-i - 1)) predefined;
  String.concat ""
    (List.map (fun n -> Printf.sprintf "pub const %s: V = V { v: %s }\n" n (value "" (predefined_exn n))) predefined
    @ List.map (fun (n, t) -> Printf.sprintf "pub const %s: V = V { v: %s }\n" n (value "" (Cblock (0, [ predefined_exn "Invalid_argument"; Cstr t ])))) ready)
