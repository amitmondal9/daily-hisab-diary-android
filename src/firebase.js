import {initializeApp} from 'firebase/app';
import {getAuth} from 'firebase/auth';
import {getFirestore} from 'firebase/firestore';

const firebaseConfig={apiKey:'AIzaSyCdsz0VS71p8KDBF1FNhqEP5KySo2ORJXs',authDomain:'daily-hisab-diary.firebaseapp.com',projectId:'daily-hisab-diary',storageBucket:'daily-hisab-diary.firebasestorage.app',messagingSenderId:'254496777320',appId:'1:254496777320:web:6a096e5e2e230bf66487dd'};
const app=initializeApp(firebaseConfig);
export const auth=getAuth(app);
export const db=getFirestore(app);
