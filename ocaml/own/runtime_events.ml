(* The library for tracing a running program, in place of OCaml's runtime_events: nobody listens, so events are not written
   anywhere. The original does the same as long as no other program asks for them. *)

module Type = struct
  type 'a t = { encode : bytes -> 'a -> int; decode : bytes -> int -> 'a }
  type span = Begin | End

  let register ~encode ~decode = { encode; decode }
  let unit = { encode = (fun _ () -> 0); decode = (fun _ _ -> ()) }
  let int = { encode = (fun b n -> Bytes.set_int64_le b 0 (Int64.of_int n); 8); decode = (fun b _ -> Int64.to_int (Bytes.get_int64_le b 0)) }
  let span = { encode = (fun b s -> Bytes.set_uint8 b 0 (match s with Begin -> 0 | End -> 1); 1); decode = (fun b _ -> if Bytes.get_uint8 b 0 = 0 then Begin else End) }
end

module User = struct
  type tag = ..
  type 'a t = { name : string; tag : tag; ty : 'a Type.t }

  let register name tag ty = { name; tag; ty }
  let write (_ : 'a t) (_ : 'a) = ()
  let name t = t.name
  let tag t = t.tag
end

module Timestamp = struct
  type t = int64
end

module Callbacks = struct
  type t = unit

  let add_user_event (_ : 'a Type.t) (_ : int -> Timestamp.t -> 'a User.t -> 'a -> unit) (t : t) = t
end
