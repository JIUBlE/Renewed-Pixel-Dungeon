//! Small C ABI used by the Renewed-native JNI adapter. Never calls Java to
//! generate content. The bounded output is count followed by up to 32 seeds.
use crate::{natural::{ItemId,source::world},catalog::TABLES};
use std::panic::{catch_unwind,AssertUnwindSafe};
#[no_mangle]
pub extern "C" fn renewed_generation_version()->i32 {crate::NATURAL_EXPERIMENT_VERSION as i32}
/// Must agree with the Java rule-revision check. Independent of app version:
/// an old R5 native binary must never answer for the new branch schedule.
#[no_mangle]
pub extern "C" fn renewed_search_revision()->i32 {3}
/// # Safety
/// Caller provides a writable array of 33 aligned i64 values.
#[no_mangle]
pub unsafe extern "C" fn renewed_scan_window(category:i32,slot:i32,level:i32,uncursed:i32,first:i32,last:i32,start:i64,count:i32,workers:i32,out:*mut i64)->i32{
    renewed_scan_scoped(category,slot,level,uncursed,first,last,start,count,workers,0,out)
}
/// Same C ABI output contract, with explicit source scope.
#[no_mangle]
pub unsafe extern "C" fn renewed_scan_scoped(category:i32,slot:i32,level:i32,uncursed:i32,first:i32,last:i32,start:i64,count:i32,workers:i32,scope:i32,out:*mut i64)->i32{
    let Some(scope)=world::SearchScope::parse(scope) else{return -1};
    if category<0||slot<0||level<0||level>255||first<1||last>24||last<first||start<0||count<=0||count>1_000_000||workers<1||workers>32||out.is_null(){return -1}
    if TABLES.get(category as usize).and_then(|t|t.names.get(slot as usize)).is_none(){return -1}
    let result=catch_unwind(AssertUnwindSafe(||world::scan_scoped(ItemId{category:category as usize,slot:slot as usize},level as u8,uncursed!=0,first as u32,last as u32,start as u64,count as u64,workers as usize,scope)));
    let Ok(Ok((matches,seeds)))=result else{return -1};
    *out=matches as i64;
    for (i,seed) in seeds.iter().enumerate(){*out.add(1+i)=*seed as i64;}
    (1+seeds.len()) as i32
}
#[cfg(test)]
mod tests{
    use super::*;
    #[test]
    fn bridge_is_exact_and_bounded(){
        let id=ItemId::parse("ChronoflowPocketWatch").unwrap();
        let expected=world::scan_range(id,0,true,1,4,23456,1024,4).unwrap();
        let mut out=[-1i64;33];
        let n=unsafe{renewed_scan_window(id.category as i32,id.slot as i32,0,1,1,4,23456,1024,4,out.as_mut_ptr())};
        assert_eq!(n as usize,expected.1.len()+1);
        assert_eq!(out[0],expected.0 as i64);
        assert_eq!(out[1..n as usize].iter().map(|&v|v as u64).collect::<Vec<_>>(),expected.1);
        assert_eq!(unsafe{renewed_scan_window(999,0,0,0,1,24,0,1,1,out.as_mut_ptr())},-1);
    }
}
