import {readFileSync} from 'node:fs'
import {initializeTestEnvironment, assertSucceeds, assertFails} from '@firebase/rules-unit-testing'
import {doc, setDoc, getDoc, deleteDoc} from 'firebase/firestore'

const env = await initializeTestEnvironment({
  projectId:'demo-studyflow',
  firestore:{host:'127.0.0.1',port:8787,rules:readFileSync('firestore.rules','utf8')}
})
try {
  const own=env.authenticatedContext('A').firestore()
  const a=doc(own,'users/A')
  const b=doc(env.authenticatedContext('B').firestore(),'users/A')
  const profile={id:1,name:'A',email:'',updatedAt:1,xp:0,level:1,streakDays:0,
    maxStreakDays:0,lastStudyDate:0,avatarIcon:'',mainGoal:'',avatarColor:'',
    gamificationEnabled:false,soundsEnabled:false,notificationsEnabled:false}
  await assertSucceeds(setDoc(a,profile))
  await assertSucceeds(getDoc(a))
  await assertFails(getDoc(b))
  await assertFails(setDoc(b,profile))
  await assertFails(deleteDoc(b))
  await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(),'users/A')))
  await assertFails(setDoc(a,{...profile,xp:'0'}))
  await assertFails(setDoc(a,{...profile,extra:true}))
  await assertFails(setDoc(a,{...profile,name:'x'.repeat(101)}))
  await assertFails(setDoc(doc(own,'users/A/tasks/test'), {name:'test'}))
  await assertSucceeds(deleteDoc(a))
  console.log('11 Firestore checks OK')
} finally { await env.cleanup() }
