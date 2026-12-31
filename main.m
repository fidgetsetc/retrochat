#import <UIKit/UIKit.h>
#import <sqlite3.h>
#import <sys/sysctl.h>
#import <CommonCrypto/CommonCrypto.h>
#define D [NSUserDefaults standardUserDefaults]
#define RGB(r,g,b) [UIColor colorWithRed:r/255. green:g/255. blue:b/255. alpha:1]
#define STYLE [D integerForKey:@"style"]
#define DARK [D boolForKey:@"dark"]
#define FREE [D boolForKey:@"free"]
#define VERSION @"1.2"

static NSArray *Providers(void){
  NSArray *defaults=FREE?@[@"Google",@"OpenRouter"]:@[@"Google",@"OpenRouter",@"OpenAI",@"Anthropic",@"Groq",@"Mistral",@"Custom"];
  NSString *saved=[D stringForKey:@"providerOrder"];
  if(!saved.length) return defaults;
  NSMutableArray *ordered=[NSMutableArray array];
  for(NSString *p in [saved componentsSeparatedByCharactersInSet:[NSCharacterSet newlineCharacterSet]]) {
    NSString *name=[p stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]];
    if([defaults containsObject:name]&&![ordered containsObject:name]) [ordered addObject:name];
  }
  for(NSString *p in defaults) if(![ordered containsObject:p]) [ordered addObject:p];
  return ordered;
}
static NSString *URLFor(NSString *p){
  if([p isEqual:@"Custom"]) return [D stringForKey:@"customURL"]?:@"";
  return @{@"Google":@"https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
   @"OpenRouter":@"https://openrouter.ai/api/v1/chat/completions",@"OpenAI":@"https://api.openai.com/v1/chat/completions",
   @"Anthropic":@"https://api.anthropic.com/v1/chat/completions",@"Groq":@"https://api.groq.com/openai/v1/chat/completions",
   @"Mistral":@"https://api.mistral.ai/v1/chat/completions"}[p];
}
static NSString *K(NSString *a,NSString *p){ return [a stringByAppendingString:p]; }
static NSString *Trim(NSString *s){ return [s?:@"" stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]]; }
static NSString *DefaultGoogleModel(void){ return @"gemini-3.8-flash"; }
static NSString *DefaultOpenRouterModel(void){ return @"openrouter/auto"; }
static NSString *FreeGoogleModel(void){ return @"gemini-3-flash-preview"; }
static NSString *FreeOpenRouterModel(void){ return @"openrouter/free"; }
// Free mode uses fixed models without overwriting the ones the user typed.
static NSString *ModelFor(NSString *p){
  if(FREE) return [p isEqual:@"Google"]?FreeGoogleModel():FreeOpenRouterModel();
  return Trim([D stringForKey:K(@"model",p)]);
}
static UIColor *Hex(NSInteger v){ return RGB(((v>>16)&255),((v>>8)&255),(v&255)); }
static UIColor *Accent(void){ return Hex([D integerForKey:@"color"]); }
static UIColor *On(void){ NSInteger v=[D integerForKey:@"color"]; return (((v>>16)&255)*299+((v>>8)&255)*587+(v&255)*114)/1000>165?[UIColor blackColor]:[UIColor whiteColor]; }
static UIColor *BG(void){ if(DARK) return RGB(24,24,28); return STYLE==0?RGB(217,222,230):STYLE==2?RGB(238,238,238):[UIColor whiteColor]; }
static UIColor *Card(void){ return DARK?RGB(44,44,50):[UIColor whiteColor]; }
static UIColor *Text(void){ return DARK?[UIColor whiteColor]:[UIColor blackColor]; }

static UIImage *Gloss(UIColor *c,CGFloat h,CGFloat radius){
  UIGraphicsBeginImageContextWithOptions(CGSizeMake(radius*2+1,h),NO,0);
  CGRect r=CGRectMake(0,0,radius*2+1,h);
  [[UIBezierPath bezierPathWithRoundedRect:r cornerRadius:radius] addClip];
  [c setFill]; UIRectFill(r);
  CGFloat col[]={1,1,1,.55, 1,1,1,.15, 0,0,0,0, 0,0,0,.15}, loc[]={0,.5,.5,1};
  CGColorSpaceRef s=CGColorSpaceCreateDeviceRGB();
  CGGradientRef g=CGGradientCreateWithColorComponents(s,col,loc,4);
  CGContextDrawLinearGradient(UIGraphicsGetCurrentContext(),g,CGPointZero,CGPointMake(0,h),0);
  CGGradientRelease(g); CGColorSpaceRelease(s);
  UIImage *i=UIGraphicsGetImageFromCurrentImageContext(); UIGraphicsEndImageContext(); return i;
}
static void Theme(UINavigationController *n){
  UINavigationBar *b=n.navigationBar; BOOL flat=STYLE==1;
  [b setBackgroundImage:nil forBarMetrics:UIBarMetricsDefault];
  UIColor *on=(STYLE==0&&DARK)?[UIColor whiteColor]:On();
  b.translucent=NO; b.barStyle=(flat?DARK:![on isEqual:[UIColor blackColor]])?UIBarStyleBlack:UIBarStyleDefault;
  if([b respondsToSelector:@selector(setBarTintColor:)]) b.barTintColor=STYLE==2?Accent():(DARK?RGB(35,35,40):nil);
  b.tintColor=flat?Accent():on;
  if(STYLE==0) [b setBackgroundImage:[Gloss(DARK?RGB(45,45,52):Accent(),64,0) resizableImageWithCapInsets:UIEdgeInsetsZero] forBarMetrics:UIBarMetricsDefault];
  b.titleTextAttributes=@{NSForegroundColorAttributeName:flat?Text():on};
  b.layer.shadowOpacity=STYLE==2?.4:0; b.layer.shadowOffset=CGSizeMake(0,2);
}

// The .deb installs a system app, whose Documents folder is shared, so keep files in our own subfolder.
static NSString *DataPath(NSString *name){
  NSString *dir=[NSHomeDirectory() stringByAppendingPathComponent:@"Documents/s73.scr.retrochat"];
  [[NSFileManager defaultManager] createDirectoryAtPath:dir withIntermediateDirectories:YES attributes:nil error:nil];
  return [dir stringByAppendingPathComponent:name];
}
static NSMutableArray *Chats, *Busy;
static BOOL IsBusy(id chat){ return [Busy indexOfObjectIdenticalTo:chat]!=NSNotFound; }
static void Save(void){ [Chats writeToFile:DataPath(@"chats.plist") atomically:YES]; }
static void LoadChats(void){
  Busy=[NSMutableArray array]; Chats=[NSMutableArray array];
  NSString *path=DataPath(@"chats.plist"); NSData *data=[NSData dataWithContentsOfFile:path]; if(!data) return;
  id saved=[NSPropertyListSerialization propertyListWithData:data options:NSPropertyListMutableContainers format:NULL error:nil];
  // Never silently overwrite a history that cannot be read.
  if(![saved isKindOfClass:[NSArray class]]){ [data writeToFile:DataPath(@"chats-damaged.plist") atomically:YES]; return; }
  for(id c in saved) if([c isKindOfClass:[NSDictionary class]]&&[c[@"messages"] isKindOfClass:[NSArray class]]&&[c[@"messages"] count]) [Chats addObject:c];
}
static sqlite3 *DB;
static void Run(NSString *sql,NSString *arg){ sqlite3_stmt *q;
  if(sqlite3_prepare_v2(DB,sql.UTF8String,-1,&q,NULL)!=SQLITE_OK) return;
  if(arg) sqlite3_bind_text(q,1,arg.UTF8String,-1,SQLITE_TRANSIENT);
  sqlite3_step(q); sqlite3_finalize(q); }
static NSArray *Notes(void){ NSMutableArray *a=[NSMutableArray array]; sqlite3_stmt *q;
  if(sqlite3_prepare_v2(DB,"SELECT id,text FROM notes ORDER BY id",-1,&q,NULL)!=SQLITE_OK) return a;
  while(sqlite3_step(q)==SQLITE_ROW) { const char *text=(const char*)sqlite3_column_text(q,1);
    [a addObject:@[@(sqlite3_column_int64(q,0)),(text?[NSString stringWithUTF8String:text]:nil)?:@""]]; }
  sqlite3_finalize(q); return a; }
static void OpenDB(void){
  if(sqlite3_open(DataPath(@"knowledge.db").UTF8String,&DB)!=SQLITE_OK) return;
  Run(@"CREATE TABLE IF NOT EXISTS notes(id INTEGER PRIMARY KEY,text TEXT)",nil);
  if([D integerForKey:@"seed"]>=4) return;
  NSString *seed=[NSString stringWithContentsOfFile:[[NSBundle mainBundle] pathForResource:@"knowledge" ofType:@"txt"] encoding:NSUTF8StringEncoding error:nil];
  for(NSString *l in [seed componentsSeparatedByString:@"\n"]) if(l.length) Run(@"INSERT INTO notes(text) SELECT ?1 WHERE NOT EXISTS(SELECT 1 FROM notes WHERE text=?1)",l);
  [D setInteger:4 forKey:@"seed"]; }
static NSString *Knowledge(void){ NSMutableString *s=[NSMutableString string]; for(NSArray *n in Notes()) [s appendFormat:@"%@\n",n[1]]; return s; }

@interface NotesList:UITableViewController<UIAlertViewDelegate> @end
@implementation NotesList
-(void)viewDidLoad{ [super viewDidLoad]; self.tableView.backgroundColor=BG();
  self.navigationItem.rightBarButtonItem=[[UIBarButtonItem alloc] initWithBarButtonSystemItem:UIBarButtonSystemItemAdd target:self action:@selector(add)]; }
-(void)ask:(NSInteger)ident text:(NSString*)t{
  UIAlertView *a=[[UIAlertView alloc] initWithTitle:@"Note" message:nil delegate:self cancelButtonTitle:@"Cancel" otherButtonTitles:@"Save",nil];
  a.alertViewStyle=UIAlertViewStylePlainTextInput; a.tag=ident; [a textFieldAtIndex:0].text=t; [a show]; }
-(void)add{ [self ask:0 text:@""]; }
-(void)alertView:(UIAlertView*)a clickedButtonAtIndex:(NSInteger)i{ NSString *t=[a textFieldAtIndex:0].text; if(i==a.cancelButtonIndex||!t.length) return;
  if(a.tag) Run([NSString stringWithFormat:@"UPDATE notes SET text=? WHERE id=%ld",(long)a.tag],t); else Run(@"INSERT INTO notes(text) VALUES(?)",t);
  [self.tableView reloadData]; }
-(NSInteger)tableView:(UITableView*)t numberOfRowsInSection:(NSInteger)s{ return Notes().count; }
-(UITableViewCell*)tableView:(UITableView*)t cellForRowAtIndexPath:(NSIndexPath*)i{ UITableViewCell *c=[UITableViewCell new];
  c.textLabel.text=Notes()[i.row][1]; c.textLabel.font=[UIFont systemFontOfSize:14]; c.textLabel.numberOfLines=2; c.textLabel.textColor=Text(); c.backgroundColor=Card(); return c; }
-(void)tableView:(UITableView*)t didSelectRowAtIndexPath:(NSIndexPath*)i{ [t deselectRowAtIndexPath:i animated:YES]; NSArray *n=Notes()[i.row]; [self ask:[n[0] integerValue] text:n[1]]; }
-(void)tableView:(UITableView*)t commitEditingStyle:(UITableViewCellEditingStyle)s forRowAtIndexPath:(NSIndexPath*)i{
  Run([NSString stringWithFormat:@"DELETE FROM notes WHERE id=%@",Notes()[i.row][0]],nil); [t reloadData]; }
@end

static NSString *DeviceNote(void){
  if(![D boolForKey:@"devInfo"]) return @"The user has an iPhone. Its model and iOS version are unknown, so do not assume them; ask if it matters.";
  char m[64]={0}; size_t n=sizeof(m)-1; sysctlbyname("hw.machine",m,&n,NULL,0); NSString *ident=[NSString stringWithUTF8String:m]?:@"unknown";
  NSDictionary *names=@{@"iPhone3,1":@"iPhone 4",@"iPhone3,2":@"iPhone 4",@"iPhone3,3":@"iPhone 4",@"iPhone4,1":@"iPhone 4s",
    @"iPhone5,1":@"iPhone 5",@"iPhone5,2":@"iPhone 5",@"iPhone5,3":@"iPhone 5c",@"iPhone5,4":@"iPhone 5c",@"iPhone6,1":@"iPhone 5s",@"iPhone6,2":@"iPhone 5s",
    @"iPhone7,1":@"iPhone 6 Plus",@"iPhone7,2":@"iPhone 6",@"iPhone8,1":@"iPhone 6s",@"iPhone8,2":@"iPhone 6s Plus",@"iPhone8,4":@"iPhone SE (1st generation)",
    @"iPhone9,1":@"iPhone 7",@"iPhone9,2":@"iPhone 7 Plus",@"iPhone9,3":@"iPhone 7",@"iPhone9,4":@"iPhone 7 Plus",
    @"iPod5,1":@"iPod touch (5th generation)",@"iPod7,1":@"iPod touch (6th generation)"};
  return [NSString stringWithFormat:@"User's device: %@ (identifier %@), iOS %@.",names[ident]?:[UIDevice currentDevice].model,ident,[UIDevice currentDevice].systemVersion]; }

@interface Editor:UIViewController
@property NSString *key;
@end
@implementation Editor { UITextView *tv; }
-(void)viewDidLoad{ [super viewDidLoad]; if([self respondsToSelector:@selector(setEdgesForExtendedLayout:)]) self.edgesForExtendedLayout=0;
  tv=[[UITextView alloc] initWithFrame:self.view.bounds]; tv.autoresizingMask=18; tv.font=[UIFont systemFontOfSize:15];
  tv.backgroundColor=Card(); tv.textColor=Text(); tv.autocorrectionType=UITextAutocorrectionTypeNo; tv.autocapitalizationType=0;
  if([self.key isEqual:@"customURL"]) tv.keyboardType=UIKeyboardTypeURL;
  tv.text=[D stringForKey:self.key];
  if([self.key isEqual:@"providerOrder"]&&!tv.text.length) tv.text=@"Google\nOpenRouter\nOpenAI\nAnthropic\nGroq\nMistral\nCustom";
  [self.view addSubview:tv];
  NSNotificationCenter *c=[NSNotificationCenter defaultCenter];
  [c addObserver:self selector:@selector(keyboard:) name:UIKeyboardWillChangeFrameNotification object:nil];
  [c addObserver:self selector:@selector(store) name:UIApplicationDidEnterBackgroundNotification object:nil]; }
-(void)dealloc{ [[NSNotificationCenter defaultCenter] removeObserver:self]; }
-(void)keyboard:(NSNotification*)n{ CGRect f=[n.userInfo[UIKeyboardFrameEndUserInfoKey] CGRectValue];
  CGFloat k=MAX(0,[UIScreen mainScreen].bounds.size.height-f.origin.y); tv.contentInset=tv.scrollIndicatorInsets=UIEdgeInsetsMake(0,0,k,0); }
-(void)store{ [D setObject:tv.text?:@"" forKey:self.key]; [D synchronize]; }
-(void)viewWillDisappear:(BOOL)a{ [super viewWillDisappear:a]; [self store]; }
@end

@interface ThemeList:UITableViewController @end
@implementation ThemeList
-(void)apply{ Theme(self.navigationController); self.tableView.backgroundView=nil; self.tableView.backgroundColor=BG(); [self.tableView reloadData]; }
-(void)viewDidLoad{ [super viewDidLoad]; self.title=@"Theme"; [self apply]; }
-(NSInteger)numberOfSectionsInTableView:(UITableView*)t{ return 2; }
-(NSInteger)tableView:(UITableView*)t numberOfRowsInSection:(NSInteger)s{ return s?2:3; }
-(NSString*)tableView:(UITableView*)t titleForHeaderInSection:(NSInteger)s{ return s?@"Appearance":@"Design"; }
-(UITableViewCell*)tableView:(UITableView*)t cellForRowAtIndexPath:(NSIndexPath*)i{ UITableViewCell *c=[UITableViewCell new];
  c.textLabel.text=(i.section?@[@"Light",@"Dark"]:@[@"iOS 6",@"iOS 7+",@"Material (beta)"])[i.row]; c.textLabel.textColor=Text(); c.backgroundColor=Card();
  if(i.row==(i.section?(NSInteger)DARK:STYLE)) c.accessoryType=UITableViewCellAccessoryCheckmark; return c; }
-(void)tableView:(UITableView*)t didSelectRowAtIndexPath:(NSIndexPath*)i{
  if(i.section) [D setBool:i.row==1 forKey:@"dark"]; else [D setInteger:i.row forKey:@"style"]; [self apply]; }
@end

@interface ColorPicker:UIViewController<UITextFieldDelegate> @end
@implementation ColorPicker { UITextField *hex; NSMutableArray *sliders; }
-(void)viewDidLoad{ [super viewDidLoad]; self.title=@"Accent colour"; if([self respondsToSelector:@selector(setEdgesForExtendedLayout:)]) self.edgesForExtendedLayout=0; self.view.backgroundColor=BG();
  CGFloat w=self.view.bounds.size.width, left=(w-304)/2;
  hex=[[UITextField alloc] initWithFrame:CGRectMake(left,10,304,32)]; hex.borderStyle=UITextBorderStyleRoundedRect; hex.textAlignment=NSTextAlignmentCenter;
  hex.delegate=self; hex.returnKeyType=UIReturnKeyDone; hex.autocorrectionType=UITextAutocorrectionTypeNo; [self.view addSubview:hex];
  int colors[]={0x007AFF,0x5AC8FA,0x009688,0x4CAF50,0x8BC34A,0xFFCC00, 0xFF9500,0xFF5722,0xF44336,0xE91E63,0x9C27B0,0x673AB7, 0x3F51B5,0x1F3A5F,0x795548,0x607D8B,0x8E8E93,0x222222};
  for(int i=0;i<18;i++){ UIButton *b=[[UIButton alloc] initWithFrame:CGRectMake(left+(i%6)*52,54+(i/6)*52,44,44)];
    b.backgroundColor=Hex(colors[i]); b.tag=colors[i]; b.layer.cornerRadius=8; [b addTarget:self action:@selector(swatch:) forControlEvents:UIControlEventTouchUpInside]; [self.view addSubview:b]; }
  sliders=[NSMutableArray array]; NSArray *tints=@[[UIColor redColor],[UIColor greenColor],[UIColor blueColor]];
  for(int i=0;i<3;i++){ UISlider *v=[[UISlider alloc] initWithFrame:CGRectMake(left,218+i*44,304,32)]; v.maximumValue=255; v.minimumTrackTintColor=tints[i];
    [v addTarget:self action:@selector(slide) forControlEvents:UIControlEventValueChanged]; [sliders addObject:v]; [self.view addSubview:v]; }
  [self pick:[D integerForKey:@"color"]]; }
-(void)pick:(NSInteger)v{ [D setInteger:v forKey:@"color"];
  for(int i=0;i<3;i++) [(UISlider*)sliders[i] setValue:(v>>(16-8*i))&255];
  hex.text=[NSString stringWithFormat:@"#%06lX",(long)v]; hex.backgroundColor=Accent(); hex.textColor=On(); Theme(self.navigationController); }
-(void)swatch:(UIButton*)b{ [hex resignFirstResponder]; [self pick:b.tag]; }
-(void)slide{ NSInteger v=0; for(UISlider *x in sliders) v=(v<<8)|(NSInteger)x.value; [self pick:v]; }
-(BOOL)textFieldShouldReturn:(UITextField*)f{ [f resignFirstResponder]; return YES; }
-(void)textFieldDidEndEditing:(UITextField*)f{ NSString *t=[f.text stringByReplacingOccurrencesOfString:@"#" withString:@""]; unsigned v=0;
  NSScanner *x=[NSScanner scannerWithString:t]; BOOL ok=t.length==6&&[x scanHexInt:&v]&&x.isAtEnd; [self pick:ok?v:[D integerForKey:@"color"]]; }
@end

// Settings file shared with Android (Crypt.java): PBKDF2-SHA256, AES-256-CBC, HMAC-SHA256.
static NSArray *FileNames(void){ return @[@"Google",@"OpenRouter",@"OpenAI",@"Anthropic",@"Groq",@"Mistral",@"Custom"]; }
static NSString *ToHex(NSData *d){ const unsigned char *b=d.bytes; NSMutableString *s=[NSMutableString string]; for(NSUInteger i=0;i<d.length;i++) [s appendFormat:@"%02x",b[i]]; return s; }
static NSData *FromHex(id s){ NSMutableData *d=[NSMutableData data]; if(![s isKindOfClass:[NSString class]]) return d;
  for(NSUInteger i=0;i+1<[s length];i+=2){ unsigned v=0; [[NSScanner scannerWithString:[s substringWithRange:NSMakeRange(i,2)]] scanHexInt:&v]; unsigned char c=v; [d appendBytes:&c length:1]; } return d; }
static NSData *Derive(NSString *pw,NSData *salt,int rounds){ NSMutableData *k=[NSMutableData dataWithLength:64]; NSData *p=[pw dataUsingEncoding:NSUTF8StringEncoding];
  CCKeyDerivationPBKDF(kCCPBKDF2,p.bytes,p.length,salt.bytes,salt.length,kCCPRFHmacAlgSHA256,rounds,k.mutableBytes,64); return k; }
static NSData *Aes(CCOperation op,NSData *keys,NSData *iv,NSData *in){ NSMutableData *out=[NSMutableData dataWithLength:in.length+16]; size_t n=0;
  if(iv.length!=16||CCCrypt(op,kCCAlgorithmAES128,kCCOptionPKCS7Padding,keys.bytes,32,iv.bytes,in.bytes,in.length,out.mutableBytes,out.length,&n)!=kCCSuccess) return nil;
  out.length=n; return out; }
static NSString *Tag(NSData *keys,NSData *salt,NSData *iv,NSData *data){ NSMutableData *all=[salt mutableCopy]; [all appendData:iv]; [all appendData:data];
  NSMutableData *t=[NSMutableData dataWithLength:32]; CCHmac(kCCHmacAlgSHA256,(const char*)keys.bytes+32,32,all.bytes,all.length,t.mutableBytes); return ToHex(t); }
static NSData *Random16(void){ NSMutableData *d=[NSMutableData dataWithLength:16]; arc4random_buf(d.mutableBytes,16); return d; }
static BOOL ExportSettings(NSString *path,NSString *pw){
  NSMutableDictionary *s=[NSMutableDictionary dictionary], *keys=[NSMutableDictionary dictionary], *models=[NSMutableDictionary dictionary];
  for(NSString *p in FileNames()){ keys[p]=[D stringForKey:K(@"keys",p)]?:@""; NSString *m=[D stringForKey:K(@"model",p)]; if(m) models[p]=m; }
  for(NSString *k in @[@"providerOrder",@"customURL",@"memory",@"system"]) s[k]=[D stringForKey:k]?:@"";
  for(NSString *k in @[@"free",@"dark",@"memOn",@"devInfo"]) s[k]=[NSNumber numberWithBool:[D boolForKey:k]];
  s[@"style"]=@(STYLE); s[@"color"]=@([D integerForKey:@"color"]); s[@"notes"]=Knowledge(); s[@"keys"]=keys; s[@"models"]=models;
  NSDictionary *out=@{@"retrochat":@1,@"settings":s};
  if(pw){ NSData *salt=Random16(), *iv=Random16(), *k=Derive(pw,salt,20000);
    NSData *data=Aes(kCCEncrypt,k,iv,[NSJSONSerialization dataWithJSONObject:s options:0 error:nil]); if(!data) return NO;
    out=@{@"retrochat":@1,@"encrypted":[NSNumber numberWithBool:YES],@"iterations":@20000,@"salt":ToHex(salt),@"iv":ToHex(iv),@"data":ToHex(data),@"mac":Tag(k,salt,iv,data)}; }
  return [[NSJSONSerialization dataWithJSONObject:out options:0 error:nil] writeToFile:path options:NSDataWritingAtomic error:nil];
}
static NSDictionary *ReadSettingsFile(NSString *path){ NSData *d=[NSData dataWithContentsOfFile:path]; if(!d||d.length>1000000) return nil;
  id j=[NSJSONSerialization JSONObjectWithData:d options:0 error:nil];
  return [j isKindOfClass:[NSDictionary class]]&&[j[@"retrochat"] isEqual:@1]?j:nil; }
static NSDictionary *Unlock(NSDictionary *j,NSString *pw){
  int rounds=[j[@"iterations"] isKindOfClass:[NSNumber class]]?[j[@"iterations"] intValue]:0; if(rounds<1||rounds>200000) return nil;
  NSData *salt=FromHex(j[@"salt"]), *iv=FromHex(j[@"iv"]), *data=FromHex(j[@"data"]), *k=Derive(pw,salt,rounds);
  if(![Tag(k,salt,iv,data) isEqual:j[@"mac"]]) return nil;
  NSData *plain=Aes(kCCDecrypt,k,iv,data); return plain?[NSJSONSerialization JSONObjectWithData:plain options:0 error:nil]:nil; }
static void ApplySettings(NSDictionary *s){
  Class str=[NSString class], num=[NSNumber class], dict=[NSDictionary class];
  for(NSString *p in FileNames()){
    if([s[@"keys"] isKindOfClass:dict]&&[s[@"keys"][p] isKindOfClass:str]) [D setObject:s[@"keys"][p] forKey:K(@"keys",p)];
    if([s[@"models"] isKindOfClass:dict]&&[s[@"models"][p] isKindOfClass:str]) [D setObject:s[@"models"][p] forKey:K(@"model",p)]; }
  for(NSString *k in @[@"providerOrder",@"customURL",@"memory",@"system"]) if([s[k] isKindOfClass:str]) [D setObject:s[k] forKey:k];
  for(NSString *k in @[@"free",@"dark",@"memOn",@"devInfo",@"style",@"color"]) if([s[k] isKindOfClass:num]) [D setInteger:[k isEqual:@"style"]?MAX(0,MIN(2,[s[k] integerValue])):[s[k] integerValue] forKey:k];
  // An empty list must not wipe the notes already on this device.
  if([s[@"notes"] isKindOfClass:str]&&Trim(s[@"notes"]).length){ Run(@"DELETE FROM notes",nil);
    for(NSString *l in [s[@"notes"] componentsSeparatedByString:@"\n"]) if(l.length) Run(@"INSERT INTO notes(text) VALUES(?)",l); }
  [D synchronize];
}

// Update check. The .deb install is handed to a file manager; nothing here runs as root.
#define REPO @"https://github.com/fidgetsetc/retrochat/"
@interface Updater:NSObject<UIAlertViewDelegate>
@end
@implementation Updater { UIViewController *host; NSURL *link; UIDocumentInteractionController *doc; }
+(Updater*)shared{ static Updater *u; if(!u) u=[Updater new]; return u; }
-(void)say:(NSString*)s{ [[[UIAlertView alloc] initWithTitle:s message:nil delegate:nil cancelButtonTitle:@"OK" otherButtonTitles:nil] show]; }
-(void)fetch:(NSURL*)url then:(void(^)(NSData*,NSInteger))done{
  NSMutableURLRequest *r=[NSMutableURLRequest requestWithURL:url]; [r setValue:@"RetroChat" forHTTPHeaderField:@"User-Agent"];
  [NSURLConnection sendAsynchronousRequest:r queue:[NSOperationQueue mainQueue] completionHandler:^(NSURLResponse *res,NSData *d,NSError *e){
    done(d,[res isKindOfClass:[NSHTTPURLResponse class]]?[(NSHTTPURLResponse*)res statusCode]:0); }]; }
-(void)check:(UIViewController*)from manual:(BOOL)manual{
  host=from; BOOL rolling=[D boolForKey:@"rolling"], deb=[[NSBundle mainBundle].bundlePath hasPrefix:@"/Applications/"];
  NSString *api=@"https://api.github.com/repos/fidgetsetc/retrochat/releases?per_page=100";
  [self fetch:[NSURL URLWithString:api] then:^(NSData *d,NSInteger code){
    id j=code==200&&d?[NSJSONSerialization JSONObjectWithData:d options:0 error:nil]:nil;
    if([j isKindOfClass:[NSDictionary class]]) j=@[j];
    if(![j isKindOfClass:[NSArray class]]){ if(manual) [self say:@"Could not check for updates."]; return; }
    long long best=BUILD_STAMP; NSString *found=nil;
    for(NSDictionary *r in j){
      NSString *body=[r[@"body"] isKindOfClass:[NSString class]]?r[@"body"]:@"";
      NSString *tag=[r[@"tag_name"] isKindOfClass:[NSString class]]?r[@"tag_name"]:@""; BOOL channelMatch=rolling?([tag hasPrefix:@"rolling-"]||[r[@"prerelease"] boolValue]):[tag hasPrefix:@"stable-v"];
       NSRange at=[body rangeOfString:@"build-stamp: "]; if(!channelMatch||at.location==NSNotFound||[r[@"draft"] boolValue]) continue;
      long long stamp=[[body substringFromIndex:NSMaxRange(at)] longLongValue]; if(stamp<=best) continue;
      for(NSDictionary *f in r[@"assets"]){ NSString *u=f[@"browser_download_url"];
        if([u hasPrefix:REPO]&&[u hasSuffix:deb?@".deb":@".ipa"]){ found=u; best=stamp; } } }
    if(!found){ if(manual) [self say:@"No newer version found."]; return; }
    link=[NSURL URLWithString:found];
    [[[UIAlertView alloc] initWithTitle:@"Update available" message:deb?@"Download it, then open it in Filza or iFile to install.":@"Download it in Safari, then install it the way you installed this app."
      delegate:self cancelButtonTitle:@"Later" otherButtonTitles:@"Download",nil] show]; }]; }
-(void)alertView:(UIAlertView*)a clickedButtonAtIndex:(NSInteger)i{
  if(i==a.cancelButtonIndex) return;
  if(![link.pathExtension isEqual:@"deb"]){ [[UIApplication sharedApplication] openURL:link]; return; }
  [self fetch:link then:^(NSData *d,NSInteger code){
    NSString *path=DataPath(@"update.deb");
    if(code!=200||![d writeToFile:path atomically:YES]){ [self say:@"Download failed."]; return; }
    doc=[UIDocumentInteractionController interactionControllerWithURL:[NSURL fileURLWithPath:path]];
    if(![doc presentOpenInMenuFromRect:host.view.bounds inView:host.view animated:YES]) [self say:[@"No app offered to open it. Install it from " stringByAppendingString:path]]; }]; }
@end

@interface Settings:UITableViewController<UIAlertViewDelegate> @end
@implementation Settings { NSArray *rows; NSDictionary *pending; }
-(NSString*)filePath:(NSString*)name{ name=Trim(name); if([name hasPrefix:@"/"]) return name;
  return [[NSHomeDirectory() stringByAppendingPathComponent:@"Documents"] stringByAppendingPathComponent:name]; }
-(void)say:(NSString*)s{ [[[UIAlertView alloc] initWithTitle:s message:nil delegate:nil cancelButtonTitle:@"OK" otherButtonTitles:nil] show]; }
-(void)ask:(NSString*)title tag:(NSInteger)tag style:(UIAlertViewStyle)style{
  UIAlertView *a=[[UIAlertView alloc] initWithTitle:title message:nil delegate:self cancelButtonTitle:@"Cancel" otherButtonTitles:@"OK",nil];
  a.tag=tag; a.alertViewStyle=style;
  if(tag==2){ [a textFieldAtIndex:0].secureTextEntry=YES; [a textFieldAtIndex:0].placeholder=@"Password"; [a textFieldAtIndex:1].placeholder=@"Repeat password"; }
  if(tag==3) [a textFieldAtIndex:0].text=@"retrochat-settings.json";
  [a show]; }
-(void)export:(NSString*)pw{ NSString *path=[self filePath:@"retrochat-settings.json"];
  [self say:ExportSettings(path,pw)?[@"Saved to " stringByAppendingString:path]:@"Export failed."]; }
-(void)confirm:(NSDictionary*)s{ if(![s isKindOfClass:[NSDictionary class]]){ [self say:@"Wrong password or damaged file."]; return; }
  pending=s; [self ask:@"Replace your settings and keys? Only import files you trust." tag:5 style:UIAlertViewStyleDefault]; }
-(instancetype)init{ self=[super initWithStyle:UITableViewStyleGrouped]; self.title=@"Settings"; return self; }
-(void)reload{
  NSMutableArray *keys=[NSMutableArray array], *models=[NSMutableArray array];
  for(NSString *p in Providers()){ [keys addObject:@[K(p,@" API keys (one per line; top tried first)"),@"edit",K(@"keys",p)]]; if(!FREE) [models addObject:@[K(p,@" model"),@"edit",K(@"model",p)]]; }
  if(!FREE) [models addObject:@[@"Custom endpoint URL",@"edit",@"customURL"]];
  rows=@[@[@[@"Free mode",@"switch",@"free"],@[@"Theme",@"theme",@""],@[@"Accent colour",@"color",@""] ,@[@"Provider retry order",@"edit",@"providerOrder"]],
    keys,models,@[@[@"Remember things about me",@"switch",@"memOn"],@[@"View / edit memory",@"edit",@"memory"],@[@"Custom instructions",@"edit",@"system"],
    @[@"Local knowledge",@"notes",@""],@[@"Share device info with AI",@"switch",@"devInfo"]],
    @[@[@"Automatic updates",@"switch",@"auto_update"],@[@"Rolling updates",@"switch",@"rolling"],@[@"Check for updates",@"update",@""]],
    @[@[@"Export settings",@"export",@""],@[@"Import settings",@"import",@""]]];
  Theme(self.navigationController); self.tableView.backgroundView=nil; self.tableView.backgroundColor=BG(); [self.tableView reloadData];
}
-(void)viewWillAppear:(BOOL)a{ [super viewWillAppear:a]; [self reload]; }
-(NSInteger)numberOfSectionsInTableView:(UITableView*)t{ return rows.count; }
-(NSInteger)tableView:(UITableView*)t numberOfRowsInSection:(NSInteger)s{ return [rows[s] count]; }
-(NSString*)tableView:(UITableView*)t titleForFooterInSection:(NSInteger)s{
  if(s==0) return @"Free mode uses only Google and OpenRouter with preset models. Provider order and key-line order determine retry order. A Google key with billing turned on can still be charged.";
  if(s==1) return @"Keys are stored unencrypted on this device.";
  if(s==3) return [NSString stringWithFormat:@"Messages, notes and memory are sent to the AI provider you use.\n\nRetroChat %@ by s73.scr",VERSION];
  if(s==4) return @"Stable checks manually published stable-v* tags. Rolling checks rolling builds. Changing channels checks the selected channel.";
  if(s==5) return @"The file includes your API keys, memory and notes, but not chats.";
  return nil; }
-(UITableViewCell*)tableView:(UITableView*)t cellForRowAtIndexPath:(NSIndexPath*)i{
  NSArray *r=rows[i.section][i.row];
  UITableViewCell *c=[[UITableViewCell alloc] initWithStyle:UITableViewCellStyleValue1 reuseIdentifier:nil];
  c.textLabel.text=r[0]; c.textLabel.font=[UIFont systemFontOfSize:15]; c.backgroundColor=Card(); c.textLabel.textColor=Text();
  if([r[1] isEqual:@"switch"]){ UISwitch *s=[UISwitch new]; s.on=[D boolForKey:r[2]]; s.onTintColor=Accent(); s.tag=i.section*100+i.row;
    [s addTarget:self action:@selector(flip:) forControlEvents:UIControlEventValueChanged]; c.accessoryView=s; }
  else if([r[1] isEqual:@"theme"]){ c.detailTextLabel.text=[NSString stringWithFormat:@"%@, %@",@[@"iOS 6",@"iOS 7+",@"Material"][STYLE],DARK?@"Dark":@"Light"]; c.accessoryType=UITableViewCellAccessoryDisclosureIndicator; }
  else if([r[1] isEqual:@"color"]){ c.detailTextLabel.text=@"●"; c.detailTextLabel.textColor=Accent(); c.accessoryType=UITableViewCellAccessoryDisclosureIndicator; }
  else c.accessoryType=UITableViewCellAccessoryDisclosureIndicator;
  return c;
}
-(void)flip:(UISwitch*)s{ NSString *k=rows[s.tag/100][s.tag%100][2]; [D setBool:s.on forKey:k];
  if([k isEqual:@"free"]){
    if(s.on){
      UIAlertView *a=[[UIAlertView alloc] initWithTitle:@"Free mode"
        message:[NSString stringWithFormat:@"Set models to known working free-tier models?\nGoogle: %@\nOpenRouter: %@",FreeGoogleModel(),FreeOpenRouterModel()]
        delegate:self cancelButtonTitle:@"Cancel" otherButtonTitles:@"Set models",nil];
      [a show];
    } else {
      [D setObject:DefaultGoogleModel() forKey:@"modelGoogle"];
      [D setObject:DefaultOpenRouterModel() forKey:@"modelOpenRouter"];
    }
  }
  [self reload]; if([k isEqual:@"rolling"]) [[Updater shared] check:self manual:YES]; else if([k isEqual:@"auto_update"]&&s.on) [[Updater shared] check:self manual:NO]; }
-(void)alertView:(UIAlertView*)a clickedButtonAtIndex:(NSInteger)i{
  if(a.tag==1){ if(i==1) [self ask:@"Set a password" tag:2 style:UIAlertViewStyleLoginAndPasswordInput]; else if(i==2) [self export:nil]; return; }
  if(a.tag){ if(i==a.cancelButtonIndex) return;
    if(a.tag==2){ NSString *p=[a textFieldAtIndex:0].text;
      if(p.length&&[p isEqual:[a textFieldAtIndex:1].text]) [self export:p]; else [self say:@"Passwords are empty or do not match. Nothing was exported."]; }
    else if(a.tag==3){ NSDictionary *j=ReadSettingsFile([self filePath:[a textFieldAtIndex:0].text]);
      if(!j) [self say:@"Could not read a RetroChat settings file there."];
      else if([j[@"encrypted"] boolValue]){ pending=j; [self ask:@"File password" tag:4 style:UIAlertViewStyleSecureTextInput]; }
      else [self confirm:j[@"settings"]]; }
    else if(a.tag==4) [self confirm:Unlock(pending,[a textFieldAtIndex:0].text)];
    else { ApplySettings(pending); pending=nil; [self reload]; }
    return; }
  if(i!=a.cancelButtonIndex){
    [D setObject:FreeGoogleModel() forKey:@"modelGoogle"];
    [D setObject:FreeOpenRouterModel() forKey:@"modelOpenRouter"];
    [self reload]; } }
-(void)tableView:(UITableView*)t didSelectRowAtIndexPath:(NSIndexPath*)i{
  NSArray *r=rows[i.section][i.row]; [t deselectRowAtIndexPath:i animated:YES];
  if([r[1] isEqual:@"update"]) [[Updater shared] check:self manual:YES];
  else if([r[1] isEqual:@"export"]){ UIAlertView *a=[[UIAlertView alloc] initWithTitle:@"Export settings" message:@"Unencrypted files expose your keys." delegate:self cancelButtonTitle:@"Cancel" otherButtonTitles:@"Encrypted",@"Unencrypted",nil]; a.tag=1; [a show]; }
  else if([r[1] isEqual:@"import"]) [self ask:@"File name in Documents, or full path" tag:3 style:UIAlertViewStylePlainTextInput];
  else if([r[1] isEqual:@"theme"]) [self.navigationController pushViewController:[ThemeList new] animated:YES];
  else if([r[1] isEqual:@"color"]) [self.navigationController pushViewController:[ColorPicker new] animated:YES];
  else if([r[1] isEqual:@"edit"]){ Editor *e=[Editor new]; e.key=r[2]; e.title=r[0]; [self.navigationController pushViewController:e animated:YES]; }
  else if([r[1] isEqual:@"notes"]){ NotesList *v=[NotesList new]; v.title=r[0]; [self.navigationController pushViewController:v animated:YES]; }
}
@end


// Attachment helpers. Files are copied into the app's Documents directory so chat history
// remains valid even if the original file is moved or deleted.
static NSString *AttachmentDirectory(void){
  NSString *dir=DataPath(@"attachments");
  [[NSFileManager defaultManager] createDirectoryAtPath:dir withIntermediateDirectories:YES attributes:nil error:nil];
  return dir;
}
static NSString *StoreFile(NSString *source,NSString *name){
  NSString *ext=[[name pathExtension] lowercaseString];
  NSString *leaf=[[NSProcessInfo processInfo] globallyUniqueString];
  if(ext.length) leaf=[leaf stringByAppendingPathExtension:ext];
  NSString *dest=[AttachmentDirectory() stringByAppendingPathComponent:leaf];
  return [[NSFileManager defaultManager] copyItemAtPath:source toPath:dest error:nil]?dest:nil;
}
static NSString *StoreImage(UIImage *image){
  NSData *data=UIImageJPEGRepresentation(image,.85);
  if(!data) return nil;
  NSString *dest=[AttachmentDirectory() stringByAppendingPathComponent:[[[NSProcessInfo processInfo] globallyUniqueString] stringByAppendingPathExtension:@"jpg"]];
  return [data writeToFile:dest atomically:YES]?dest:nil;
}
static BOOL IsImageFile(NSString *path){
  NSString *e=[[path pathExtension] lowercaseString];
  return [@[@"jpg",@"jpeg",@"png",@"gif",@"tif",@"tiff",@"bmp"] containsObject:e];
}
static BOOL IsPDFFile(NSString *path){ return [[[path pathExtension] lowercaseString] isEqual:@"pdf"]; }
static BOOL IsTextFile(NSString *path){
  NSString *e=[[path pathExtension] lowercaseString];
  return [@[@"txt",@"text",@"md",@"markdown",@"csv",@"tsv",@"json",@"xml",@"html",@"htm",@"css",@"js",@"m",@"h",@"c",@"cc",@"cpp",@"hpp",@"sh",@"bash",@"zsh",@"log",@"plist",@"yaml",@"yml",@"ini",@"cfg",@"conf",@"py",@"rb",@"java",@"swift",@"sql",@"diff",@"patch",@"toml",@"properties",@"gradle",@"kt",@"rs",@"go",@"php"] containsObject:e] || [[path lastPathComponent] isEqual:@"Makefile"];
}
static BOOL IsSupportedAttachment(NSString *path){ return IsImageFile(path)||IsPDFFile(path)||IsTextFile(path); }
static NSString *Base64(NSData *data){
  static const char table[]="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
  const unsigned char *bytes=(const unsigned char *)[data bytes]; NSUInteger n=[data length];
  NSMutableString *out=[NSMutableString stringWithCapacity:((n+2)/3)*4];
  for(NSUInteger i=0;i<n;i+=3){
    unsigned int a=bytes[i], b=i+1<n?bytes[i+1]:0, c=i+2<n?bytes[i+2]:0;
    char q[4]={table[a>>2],table[((a&3)<<4)|(b>>4)],i+1<n?table[((b&15)<<2)|(c>>6)]:'=',i+2<n?table[c&63]:'='};
    [out appendFormat:@"%c%c%c%c",q[0],q[1],q[2],q[3]];
  }
  return out;
}
static void AddImagePart(NSMutableArray *parts,UIImage *image){
  if(!image) return;
  CGFloat longest=MAX(image.size.width,image.size.height), scale=longest>1200?1200/longest:1;
  CGSize size=CGSizeMake(MAX(1,round(image.size.width*scale)),MAX(1,round(image.size.height*scale)));
  UIGraphicsBeginImageContext(size); [image drawInRect:CGRectMake(0,0,size.width,size.height)];
  UIImage *small=UIGraphicsGetImageFromCurrentImageContext(); UIGraphicsEndImageContext();
  NSData *data=UIImageJPEGRepresentation(small,.72); if(!data) return;
  NSString *url=[@"data:image/jpeg;base64," stringByAppendingString:Base64(data)];
  [parts addObject:@{@"type":@"image_url",@"image_url":@{@"url":url}}];
}
static void AddPDFParts(NSMutableArray *parts,NSString *path){
  CGPDFDocumentRef doc=CGPDFDocumentCreateWithURL((__bridge CFURLRef)[NSURL fileURLWithPath:path]);
  if(!doc) return;
  size_t count=MIN((size_t)5,CGPDFDocumentGetNumberOfPages(doc));
  for(size_t i=1;i<=count;i++){
    CGPDFPageRef page=CGPDFDocumentGetPage(doc,i); if(!page) continue;
    CGRect box=CGPDFPageGetBoxRect(page,kCGPDFMediaBox);
    CGFloat longest=MAX(box.size.width,box.size.height); if(longest<=0) continue;
    CGFloat scale=MIN(1.0,1200/longest);
    CGSize size=CGSizeMake(MAX(1,round(box.size.width*scale)),MAX(1,round(box.size.height*scale)));
    UIGraphicsBeginImageContext(size); CGContextRef ctx=UIGraphicsGetCurrentContext();
    CGContextSetRGBFillColor(ctx,1,1,1,1); CGContextFillRect(ctx,CGRectMake(0,0,size.width,size.height));
    CGContextTranslateCTM(ctx,0,size.height); CGContextScaleCTM(ctx,scale,-scale); CGContextDrawPDFPage(ctx,page);
    UIImage *image=UIGraphicsGetImageFromCurrentImageContext(); UIGraphicsEndImageContext();
    AddImagePart(parts,image);
  }
  CGPDFDocumentRelease(doc);
}
static id MessageContent(NSDictionary *message){
  NSString *body=[message[@"content"] isKindOfClass:[NSString class]]?message[@"content"]:@"";
  NSMutableString *text=[NSMutableString stringWithString:body];
  NSMutableArray *parts=[NSMutableArray array];
  for(NSDictionary *attachment in message[@"attachments"]){
    NSString *path=attachment[@"path"], *name=attachment[@"name"]?:[path lastPathComponent];
    if(IsTextFile(path)){
      NSString *contents=[NSString stringWithContentsOfFile:path encoding:NSUTF8StringEncoding error:nil];
      if(contents){
        if(contents.length>100000) contents=[contents substringToIndex:100000];
        [text appendFormat:@"\n\n--- Attached file: %@ ---\n%@\n--- End of %@ ---",name,contents,name];
      }
    } else if(IsImageFile(path)){
      UIImage *image=[UIImage imageWithContentsOfFile:path]; AddImagePart(parts,image);
    } else if(IsPDFFile(path)) AddPDFParts(parts,path);
  }
  if(!parts.count) return text;
  NSMutableArray *content=[NSMutableArray arrayWithObject:@{@"type":@"text",@"text":text}];
  [content addObjectsFromArray:parts]; return content;
}

@interface FilesBrowser:UITableViewController
@property (nonatomic,strong) NSString *directory;
@property (nonatomic,strong) NSMutableArray *selected;
@property (nonatomic,copy) void (^completion)(NSArray *);
-(id)initWithDirectory:(NSString *)directory selected:(NSMutableArray *)selected completion:(void (^)(NSArray *))completion;
@end
@implementation FilesBrowser { NSArray *items; }
-(id)initWithDirectory:(NSString *)directory selected:(NSMutableArray *)selected completion:(void (^)(NSArray *))completion{
  self=[super initWithStyle:UITableViewStylePlain];
  if(self){ self.directory=directory; self.selected=selected; self.completion=completion; }
  return self;
}
-(void)viewDidLoad{
  [super viewDidLoad]; self.title=[self.directory isEqual:@"/"]?@"Files":[self.directory lastPathComponent];
  self.navigationItem.rightBarButtonItem=[[UIBarButtonItem alloc] initWithTitle:@"Done" style:UIBarButtonItemStyleDone target:self action:@selector(done)];
  [self reloadItems];
}
-(void)reloadItems{
  NSMutableArray *found=[NSMutableArray array];
  NSArray *names=[[NSFileManager defaultManager] contentsOfDirectoryAtPath:self.directory error:nil];
  for(NSString *name in names){
    if([name hasPrefix:@"."]) continue;
    NSString *path=[self.directory stringByAppendingPathComponent:name]; BOOL isDir=NO;
    NSDictionary *attrs=[[NSFileManager defaultManager] attributesOfItemAtPath:path error:nil];
    isDir=[[attrs objectForKey:NSFileType] isEqual:NSFileTypeDirectory];
    unsigned long long bytes=[[attrs objectForKey:NSFileSize] unsignedLongLongValue];
    if(isDir||(IsSupportedAttachment(path)&&bytes<=15ULL*1024ULL*1024ULL))
      [found addObject:@{@"name":name,@"path":path,@"directory":@(isDir)}];
  }
  items=[found sortedArrayUsingComparator:^NSComparisonResult(NSDictionary *a,NSDictionary *b){
    BOOL ad=[a[@"directory"] boolValue], bd=[b[@"directory"] boolValue];
    if(ad!=bd) return ad?NSOrderedAscending:NSOrderedDescending;
    return [a[@"name"] localizedCaseInsensitiveCompare:b[@"name"]];
  }];
  [self.tableView reloadData];
}
-(void)done{
  if(self.completion) self.completion(self.selected);
  [self.navigationController dismissViewControllerAnimated:YES completion:nil];
}
-(NSInteger)tableView:(UITableView*)t numberOfRowsInSection:(NSInteger)s{ return items.count; }
-(UITableViewCell*)tableView:(UITableView*)t cellForRowAtIndexPath:(NSIndexPath*)i{
  UITableViewCell *c=[[UITableViewCell alloc] initWithStyle:UITableViewCellStyleSubtitle reuseIdentifier:nil];
  NSDictionary *item=items[i.row]; BOOL dir=[item[@"directory"] boolValue];
  c.textLabel.text=item[@"name"]; c.textLabel.textColor=Text(); c.backgroundColor=Card();
  c.detailTextLabel.text=dir?@"Folder":@"Attachment"; c.detailTextLabel.textColor=[UIColor grayColor];
  if(dir) c.accessoryType=UITableViewCellAccessoryDisclosureIndicator;
  else {
    BOOL chosen=NO; for(NSDictionary *f in self.selected) if([f[@"path"] isEqual:item[@"path"]]){ chosen=YES; break; }
    c.accessoryType=chosen?UITableViewCellAccessoryCheckmark:UITableViewCellAccessoryNone;
  }
  return c;
}
-(void)tableView:(UITableView*)t didSelectRowAtIndexPath:(NSIndexPath*)i{
  [t deselectRowAtIndexPath:i animated:YES]; NSDictionary *item=items[i.row]; NSString *path=item[@"path"];
  if([item[@"directory"] boolValue]){
    FilesBrowser *next=[[FilesBrowser alloc] initWithDirectory:path selected:self.selected completion:self.completion];
    [self.navigationController pushViewController:next animated:YES];
  } else {
    NSUInteger found=NSNotFound;
    for(NSUInteger n=0;n<self.selected.count;n++) if([self.selected[n][@"path"] isEqual:path]){ found=n; break; }
    if(found==NSNotFound) [self.selected addObject:@{@"path":path,@"name":item[@"name"]}];
    else [self.selected removeObjectAtIndex:found];
    [t reloadRowsAtIndexPaths:@[i] withRowAnimation:UITableViewRowAnimationNone];
  }
}
@end

@interface Chat:UIViewController<UITableViewDataSource,UITableViewDelegate,UIActionSheetDelegate,UIImagePickerControllerDelegate,UINavigationControllerDelegate>
@property NSMutableDictionary *chat;
@end
// Very tall labels draw blank on old devices, so long messages are shown as several bubbles.
static NSArray *Pieces(NSString *s){
  NSMutableArray *a=[NSMutableArray array];
  while(s.length){
    NSUInteger end=0, lines=0;
    while(end<s.length&&end<1200&&lines<60) if([s characterAtIndex:end++]=='\n') lines++;
    if(end<s.length){
      NSRange gap=[s rangeOfString:@"\n" options:NSBackwardsSearch range:NSMakeRange(0,end)];
      if(gap.location==NSNotFound||gap.location<end/2) gap=[s rangeOfString:@" " options:NSBackwardsSearch range:NSMakeRange(0,end)];
      if(gap.location!=NSNotFound&&gap.location>=end/2) end=gap.location+1;
      else { NSUInteger cut=[s rangeOfComposedCharacterSequenceAtIndex:end].location; if(cut) end=cut; }
    }
    [a addObject:[s substringToIndex:end]]; s=[s substringFromIndex:end];
  }
  return a;
}
@implementation Chat { UITableView *table; UITextField *field; UIButton *send; UIButton *attach; UIView *bar; UIScrollView *attachmentPreview; CGFloat kb; NSMutableArray *rows; NSMutableArray *pendingAttachments; }
-(void)viewDidLoad{ [super viewDidLoad]; if([self respondsToSelector:@selector(setEdgesForExtendedLayout:)]) self.edgesForExtendedLayout=0;
  table=[UITableView new]; table.dataSource=self; table.delegate=self; table.separatorStyle=0; table.backgroundColor=BG();
  if([table respondsToSelector:@selector(setKeyboardDismissMode:)]) table.keyboardDismissMode=UIScrollViewKeyboardDismissModeOnDrag;
  bar=[UIView new]; bar.backgroundColor=Card(); pendingAttachments=[NSMutableArray array];
  attachmentPreview=[UIScrollView new]; attachmentPreview.showsHorizontalScrollIndicator=NO; attachmentPreview.backgroundColor=Card(); [bar addSubview:attachmentPreview];
  attach=[UIButton buttonWithType:UIButtonTypeCustom]; [attach setTitle:@"+" forState:UIControlStateNormal]; [attach setTitleColor:Accent() forState:UIControlStateNormal];
  attach.titleLabel.font=[UIFont boldSystemFontOfSize:27]; [attach addTarget:self action:@selector(attachmentMenu) forControlEvents:UIControlEventTouchUpInside];
  field=[UITextField new]; field.borderStyle=UITextBorderStyleRoundedRect; field.placeholder=@"Message"; field.textColor=[UIColor blackColor];
  send=[UIButton buttonWithType:UIButtonTypeCustom]; [send setTitle:@"Send" forState:0]; [send setTitleColor:On() forState:0];
  [send setBackgroundImage:[Gloss(Accent(),32,STYLE==2?2:8) resizableImageWithCapInsets:UIEdgeInsetsMake(0,8,0,8)] forState:0];
  if(STYLE!=0){ [send setBackgroundImage:nil forState:0]; send.backgroundColor=STYLE==2?Accent():nil; [send setTitleColor:STYLE==1?Accent():On() forState:0]; send.layer.cornerRadius=STYLE==2?16:0; }
  [send addTarget:self action:@selector(send) forControlEvents:UIControlEventTouchUpInside];
  [bar addSubview:attach]; [bar addSubview:field]; [bar addSubview:send]; [self.view addSubview:table]; [self.view addSubview:bar];
  NSNotificationCenter *c=[NSNotificationCenter defaultCenter];
  [c addObserver:self selector:@selector(keyboard:) name:UIKeyboardWillChangeFrameNotification object:nil];
  // A reply can arrive after this chat was closed and opened again.
  [c addObserver:self selector:@selector(changed:) name:@"chat" object:nil];
  [self refresh];
}
-(void)dealloc{ [[NSNotificationCenter defaultCenter] removeObserver:self]; table.delegate=nil; table.dataSource=nil; }
-(void)viewDidLayoutSubviews{ [super viewDidLayoutSubviews]; CGFloat w=self.view.bounds.size.width, h=self.view.bounds.size.height-kb;
  CGFloat previewH=pendingAttachments.count?76:0, barH=44+previewH;
  table.frame=CGRectMake(0,0,w,h-barH); bar.frame=CGRectMake(0,h-barH,w,barH);
  attachmentPreview.frame=CGRectMake(0,0,w,previewH); attachmentPreview.hidden=!pendingAttachments.count;
  attach.frame=CGRectMake(4,previewH+5,34,34); field.frame=CGRectMake(40,previewH+7,w-116,30); send.frame=CGRectMake(w-68,previewH+6,60,32); }
-(void)keyboard:(NSNotification*)n{ CGRect f=[n.userInfo[UIKeyboardFrameEndUserInfoKey] CGRectValue];
  kb=MAX(0,[UIScreen mainScreen].bounds.size.height-f.origin.y); [self.view setNeedsLayout]; [self.view layoutIfNeeded]; [self refresh]; }
-(void)changed:(NSNotification*)n{ if(n.object==self.chat) [self refresh]; }
-(void)status{ BOOL busy=IsBusy(self.chat); self.title=busy?@"Thinking…":@"Chat"; send.enabled=!busy; send.alpha=busy?.5:1; }
-(void)refresh{ rows=[NSMutableArray array];
  for(NSDictionary *m in self.chat[@"messages"]){
    NSString *display=m[@"content"]?:@"";
    NSArray *pieces=Pieces(display);
    if(!pieces.count&&[m[@"attachments"] count]) pieces=@[@""];
    for(NSUInteger n=0;n<pieces.count;n++) [rows addObject:@[m,pieces[n],@(n==pieces.count-1)]];
  }
  [table reloadData]; [self status];
  if(rows.count) [table scrollToRowAtIndexPath:[NSIndexPath indexPathForRow:rows.count-1 inSection:0] atScrollPosition:UITableViewScrollPositionBottom animated:NO]; }
-(NSInteger)tableView:(UITableView*)t numberOfRowsInSection:(NSInteger)s{ return rows.count; }
-(CGSize)sizeFor:(NSString*)s{
  UIFont *font=[UIFont systemFontOfSize:15];
  if([s respondsToSelector:@selector(boundingRectWithSize:options:attributes:context:)])
    return [s boundingRectWithSize:CGSizeMake(230,CGFLOAT_MAX) options:NSStringDrawingUsesLineFragmentOrigin attributes:@{NSFontAttributeName:font} context:nil].size;
  return [s sizeWithFont:font constrainedToSize:CGSizeMake(230,CGFLOAT_MAX) lineBreakMode:NSLineBreakByWordWrapping];
  }
-(CGFloat)tableView:(UITableView*)t heightForRowAtIndexPath:(NSIndexPath*)i{
  NSArray *row=rows[i.row]; CGFloat h=ceil([self sizeFor:row[1]].height)+28;
  if([row[2] boolValue]&&[row[0][@"attachments"] count]) h+=128;
  return h;
}
-(UITableViewCell*)tableView:(UITableView*)t cellForRowAtIndexPath:(NSIndexPath*)i{
  NSArray *row=rows[i.row]; NSDictionary *m=row[0]; NSString *text=row[1]; BOOL showFiles=[row[2] boolValue]&&[m[@"attachments"] count];
  BOOL me=[m[@"role"] isEqual:@"user"]; CGSize z=[self sizeFor:text]; CGFloat textH=ceil(z.height);
  UITableViewCell *c=[UITableViewCell new]; c.backgroundColor=[UIColor clearColor]; c.selectionStyle=0;
  CGFloat w=MAX(ceil(z.width)+24,showFiles?136:24), x=me?t.bounds.size.width-w-8:8, rad=STYLE==2?2:16;
  CGFloat bubbleH=textH+20+(showFiles?128:0);
  UIView *b=[[UIView alloc] initWithFrame:CGRectMake(x,4,w,bubbleH)]; UIColor *col=me?Accent():Card();
  b.backgroundColor=col; b.layer.cornerRadius=rad;
  if(STYLE==0){ UIImageView *g=[[UIImageView alloc] initWithImage:[Gloss(col,b.frame.size.height,16) resizableImageWithCapInsets:UIEdgeInsetsMake(0,16,0,16)]]; g.frame=b.bounds; b.backgroundColor=nil; [b addSubview:g]; }
  if(STYLE!=1){ b.layer.shadowOpacity=.3; b.layer.shadowRadius=1; b.layer.shadowOffset=CGSizeMake(0,1); }
  else if(!me&&!DARK) b.backgroundColor=RGB(229,229,234);
  UILabel *l=[[UILabel alloc] initWithFrame:CGRectMake(12,10,ceil(z.width),textH)]; l.numberOfLines=0; l.font=[UIFont systemFontOfSize:15]; l.text=text; l.textColor=me?On():Text();
  [b addSubview:l];
  if(showFiles){
    UIScrollView *strip=[[UIScrollView alloc] initWithFrame:CGRectMake(8,textH+16,w-16,120)]; strip.showsHorizontalScrollIndicator=NO;
    CGFloat fx=0;
    for(NSDictionary *file in m[@"attachments"]){
      NSString *path=file[@"path"], *name=file[@"name"]?:@"File";
      UIView *tile=[[UIView alloc] initWithFrame:CGRectMake(fx,0,112,116)]; tile.backgroundColor=me?[UIColor colorWithWhite:0 alpha:.13]:BG(); tile.layer.cornerRadius=7; tile.clipsToBounds=YES;
      UIImageView *thumb=[[UIImageView alloc] initWithFrame:CGRectMake(6,6,100,92)]; thumb.contentMode=UIViewContentModeScaleAspectFit; thumb.clipsToBounds=YES;
      UIImage *image=IsImageFile(path)?[UIImage imageWithContentsOfFile:path]:nil;
      if(!image&&IsPDFFile(path)){
        CGPDFDocumentRef doc=CGPDFDocumentCreateWithURL((__bridge CFURLRef)[NSURL fileURLWithPath:path]);
        if(doc){ CGPDFPageRef page=CGPDFDocumentGetPage(doc,1); if(page){
          CGRect box=CGPDFPageGetBoxRect(page,kCGPDFMediaBox); CGFloat longest=MAX(box.size.width,box.size.height);
          if(longest>0){ CGFloat scale=MIN(1.0,180/longest); CGSize size=CGSizeMake(MAX(1,box.size.width*scale),MAX(1,box.size.height*scale));
            UIGraphicsBeginImageContext(size); CGContextRef ctx=UIGraphicsGetCurrentContext();
            CGContextSetRGBFillColor(ctx,1,1,1,1); CGContextFillRect(ctx,CGRectMake(0,0,size.width,size.height));
            CGContextTranslateCTM(ctx,0,size.height); CGContextScaleCTM(ctx,scale,-scale); CGContextDrawPDFPage(ctx,page);
            image=UIGraphicsGetImageFromCurrentImageContext(); UIGraphicsEndImageContext(); }
        } CGPDFDocumentRelease(doc); }
      }
      if(image) thumb.image=image;
      else if(IsTextFile(path)) {
        NSString *preview=[NSString stringWithContentsOfFile:path encoding:NSUTF8StringEncoding error:nil]?:@"";
        if(preview.length>220) preview=[[preview substringToIndex:220] stringByAppendingString:@"…"];
        UILabel *snippet=[[UILabel alloc] initWithFrame:thumb.bounds]; snippet.text=preview; snippet.numberOfLines=0; snippet.font=[UIFont systemFontOfSize:8]; snippet.textColor=me?On():Text(); snippet.backgroundColor=[UIColor colorWithWhite:0 alpha:.04]; [thumb addSubview:snippet];
      } else { UILabel *glyph=[[UILabel alloc] initWithFrame:thumb.bounds]; glyph.text=IsPDFFile(path)?@"PDF":@"FILE";
        glyph.textAlignment=NSTextAlignmentCenter; glyph.font=[UIFont boldSystemFontOfSize:20]; glyph.textColor=me?On():Accent(); [thumb addSubview:glyph]; }
      [tile addSubview:thumb];
      UILabel *nameLabel=[[UILabel alloc] initWithFrame:CGRectMake(4,101,104,13)]; nameLabel.text=name; nameLabel.font=[UIFont systemFontOfSize:9];
      nameLabel.textAlignment=NSTextAlignmentCenter; nameLabel.textColor=me?On():Text(); nameLabel.lineBreakMode=NSLineBreakByTruncatingMiddle;
      [tile addSubview:nameLabel]; [strip addSubview:tile]; fx+=118;
    }
    strip.contentSize=CGSizeMake(fx,120); [b addSubview:strip];
  }
  [c.contentView addSubview:b]; return c;
}
-(void)tableView:(UITableView*)t didSelectRowAtIndexPath:(NSIndexPath*)i{ [UIPasteboard generalPasteboard].string=rows[i.row][0][@"content"];
  self.title=@"Copied"; [self performSelector:@selector(status) withObject:nil afterDelay:1]; }
-(void)updateAttachmentUI{
  field.placeholder=pendingAttachments.count?[NSString stringWithFormat:@"Message (%lu attached)",(unsigned long)pendingAttachments.count]:@"Message";
  for(UIView *v in [attachmentPreview.subviews copy]) [v removeFromSuperview];
  CGFloat x=6;
  for(NSUInteger i=0;i<pendingAttachments.count;i++){
    NSDictionary *file=pendingAttachments[i]; NSString *path=file[@"path"], *name=file[@"name"]?:@"File";
    UIView *tile=[[UIView alloc] initWithFrame:CGRectMake(x,3,68,68)]; tile.backgroundColor=BG(); tile.layer.cornerRadius=7; tile.tag=i;
    UIImageView *thumb=[[UIImageView alloc] initWithFrame:CGRectMake(11,3,46,44)]; thumb.contentMode=UIViewContentModeScaleAspectFit;
    UIImage *image=IsImageFile(path)?[UIImage imageWithContentsOfFile:path]:nil;
    if(!image&&IsPDFFile(path)){
      CGPDFDocumentRef doc=CGPDFDocumentCreateWithURL((__bridge CFURLRef)[NSURL fileURLWithPath:path]);
      if(doc){ CGPDFPageRef page=CGPDFDocumentGetPage(doc,1); if(page){ CGRect box=CGPDFPageGetBoxRect(page,kCGPDFMediaBox); CGFloat scale=MIN(1.0,180/MAX(box.size.width,box.size.height)); CGSize size=CGSizeMake(MAX(1,box.size.width*scale),MAX(1,box.size.height*scale));
          UIGraphicsBeginImageContext(size); CGContextRef ctx=UIGraphicsGetCurrentContext(); CGContextSetRGBFillColor(ctx,1,1,1,1); CGContextFillRect(ctx,CGRectMake(0,0,size.width,size.height)); CGContextTranslateCTM(ctx,0,size.height); CGContextScaleCTM(ctx,scale,-scale); CGContextDrawPDFPage(ctx,page); image=UIGraphicsGetImageFromCurrentImageContext(); UIGraphicsEndImageContext(); }
        CGPDFDocumentRelease(doc); }
    }
    if(image) thumb.image=image; else { UILabel *glyph=[[UILabel alloc] initWithFrame:thumb.bounds]; glyph.text=IsPDFFile(path)?@"PDF":(IsTextFile(path)?@"TXT":@"FILE"); glyph.textAlignment=NSTextAlignmentCenter; glyph.font=[UIFont boldSystemFontOfSize:13]; glyph.textColor=Accent(); [thumb addSubview:glyph]; }
    [tile addSubview:thumb];
    UILabel *label=[[UILabel alloc] initWithFrame:CGRectMake(2,48,64,17)]; label.text=name; label.font=[UIFont systemFontOfSize:9]; label.textAlignment=NSTextAlignmentCenter; label.textColor=Text(); label.lineBreakMode=NSLineBreakByTruncatingMiddle; [tile addSubview:label];
    UIButton *remove=[UIButton buttonWithType:UIButtonTypeCustom]; remove.frame=CGRectMake(50,0,18,18); remove.backgroundColor=RGB(210,55,55); remove.layer.cornerRadius=9; [remove setTitle:@"×" forState:UIControlStateNormal]; remove.titleLabel.font=[UIFont boldSystemFontOfSize:14]; remove.tag=i; [remove addTarget:self action:@selector(removeAttachment:) forControlEvents:UIControlEventTouchUpInside]; [tile addSubview:remove];
    [attachmentPreview addSubview:tile]; x+=74;
  }
  attachmentPreview.contentSize=CGSizeMake(x,76); [self.view setNeedsLayout];
}
-(void)removeAttachment:(UIButton*)button{
  if(button.tag<pendingAttachments.count){ [pendingAttachments removeObjectAtIndex:button.tag]; [self updateAttachmentUI]; }
}
-(void)attachmentMenu{
  UIActionSheet *menu=[[UIActionSheet alloc] initWithTitle:@"Add attachment" delegate:self cancelButtonTitle:@"Cancel" destructiveButtonTitle:nil otherButtonTitles:@"Camera",@"Photos",@"Files",pendingAttachments.count?@"Clear attachments":nil,nil];
  [menu showInView:self.view];
}
-(void)actionSheet:(UIActionSheet*)sheet clickedButtonAtIndex:(NSInteger)button{
  if(button==0){
    if(![UIImagePickerController isSourceTypeAvailable:UIImagePickerControllerSourceTypeCamera]){
      UIAlertView *a=[[UIAlertView alloc] initWithTitle:@"Camera unavailable" message:@"This device does not have an available camera." delegate:nil cancelButtonTitle:@"OK" otherButtonTitles:nil]; [a show]; return;
    }
    [self openImagePicker:UIImagePickerControllerSourceTypeCamera];
  } else if(button==1) [self openImagePicker:UIImagePickerControllerSourceTypePhotoLibrary];
  else if(button==2) [self openFiles];
  else if(button==3&&pendingAttachments.count){ [pendingAttachments removeAllObjects]; [self updateAttachmentUI]; }
}
-(void)openImagePicker:(UIImagePickerControllerSourceType)source{
  if(![UIImagePickerController isSourceTypeAvailable:source]) return;
  UIImagePickerController *picker=[UIImagePickerController new]; picker.sourceType=source; picker.delegate=self;
  [self presentViewController:picker animated:YES completion:nil];
}
-(void)imagePickerController:(UIImagePickerController*)picker didFinishPickingMediaWithInfo:(NSDictionary*)info{
  UIImage *image=info[UIImagePickerControllerOriginalImage]; NSString *path=image?StoreImage(image):nil;
  if(path) [pendingAttachments addObject:@{@"name":[NSString stringWithFormat:@"Photo %lu.jpg",(unsigned long)pendingAttachments.count+1],@"path":path}];
  [picker dismissViewControllerAnimated:YES completion:^{ [self updateAttachmentUI]; }];
}
-(void)imagePickerControllerDidCancel:(UIImagePickerController*)picker{ [picker dismissViewControllerAnimated:YES completion:nil]; }
-(void)openFiles{
  NSMutableArray *selected=[NSMutableArray array];
  FilesBrowser *browser=[[FilesBrowser alloc] initWithDirectory:@"/" selected:selected completion:^(NSArray *files){
    for(NSDictionary *file in files){
      NSString *source=file[@"path"], *path=StoreFile(source,file[@"name"]);
      if(!path) continue;
      BOOL exists=NO; for(NSDictionary *old in pendingAttachments) if([old[@"name"] isEqual:file[@"name"]]&&[old[@"path"] isEqual:path]){ exists=YES; break; }
      if(!exists) [pendingAttachments addObject:@{@"name":file[@"name"],@"path":path}];
    }
    [self updateAttachmentUI];
  }];
  UINavigationController *nav=[[UINavigationController alloc] initWithRootViewController:browser]; Theme(nav);
  [self presentViewController:nav animated:YES completion:nil];
}
-(void)add:(NSString*)role text:(NSString*)s error:(BOOL)error{
  [self.chat[@"messages"] addObject:error?@{@"role":role,@"content":s,@"error":@YES}:@{@"role":role,@"content":s}];
  Save(); [[NSNotificationCenter defaultCenter] postNotificationName:@"chat" object:self.chat]; }
-(void)send{
  NSString *s=Trim(field.text); if(IsBusy(self.chat)||(!s.length&&!pendingAttachments.count)) return;
  NSMutableArray *tries=[NSMutableArray array]; BOOL anyKey=NO;
  for(NSString *p in Providers()) for(NSString *k in [[D stringForKey:K(@"keys",p)] componentsSeparatedByCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]]) if(k.length){
    anyKey=YES; if(ModelFor(p).length&&Trim(URLFor(p)).length) [tries addObject:@[p,k]]; }
  field.text=@"";
  if(![self.chat[@"messages"] count]){
    NSString *title=s.length?[s stringByReplacingOccurrencesOfString:@"\n" withString:@" "]:pendingAttachments[0][@"name"];
    if(title.length>60) title=[title substringToIndex:[title rangeOfComposedCharacterSequenceAtIndex:60].location];
    self.chat[@"title"]=title;
  }
  // Chats are only listed once they contain something.
  if([Chats indexOfObjectIdenticalTo:self.chat]==NSNotFound) [Chats insertObject:self.chat atIndex:0];
  NSMutableDictionary *user=[@{@"role":@"user",@"content":s,@"attachments":[pendingAttachments copy]} mutableCopy];
  [self.chat[@"messages"] addObject:user]; [pendingAttachments removeAllObjects]; [self updateAttachmentUI];
  Save(); [[NSNotificationCenter defaultCenter] postNotificationName:@"chat" object:self.chat];
  if(!tries.count){ [self add:@"assistant" text:anyKey?@"In Settings, set a model for each provider you added a key for (Custom also needs an endpoint URL).":@"Add an API key in Settings first." error:YES]; return; }
  NSDateFormatter *date=[NSDateFormatter new]; date.dateStyle=NSDateFormatterFullStyle; date.timeStyle=NSDateFormatterShortStyle;
  NSMutableString *sys=[NSMutableString stringWithFormat:@"You are a helpful assistant. It is %@.\n%@\nReference notes:\n%@",[date stringFromDate:[NSDate date]],[D stringForKey:@"system"]?:@"",Knowledge()];
  if([D boolForKey:@"memOn"]) [sys appendFormat:@"\nKnown about the user:\n%@\nIf the user shares a new lasting fact about themselves, end with <mem>the fact</mem>. Never store passwords or keys.",[D stringForKey:@"memory"]?:@""];
  [sys appendFormat:@"\n%@",DeviceNote()];
  // Send recent history without our own error messages, starting from a user turn.
  NSMutableArray *history=[NSMutableArray array];
  for(NSDictionary *m in self.chat[@"messages"]) if(![m[@"error"] boolValue]) [history addObject:@{@"role":m[@"role"],@"content":MessageContent(m)}];
  while(history.count>20||(history.count&&![history[0][@"role"] isEqual:@"user"])) [history removeObjectAtIndex:0];
  NSMutableArray *msgs=[NSMutableArray arrayWithObject:@{@"role":@"system",@"content":sys}];
  [msgs addObjectsFromArray:history];
  [Busy addObject:self.chat]; [self status];
  [self attempt:tries index:(NSUInteger)[D integerForKey:@"last"]%tries.count count:0 messages:msgs];
}
-(void)attempt:(NSArray*)tries index:(NSUInteger)i count:(NSUInteger)n messages:(NSArray*)msgs{
  NSString *p=tries[i][0];
  NSURL *url=[NSURL URLWithString:Trim(URLFor(p))]?:[NSURL URLWithString:@"https://invalid.invalid"];
  NSMutableURLRequest *r=[NSMutableURLRequest requestWithURL:url];
  r.HTTPMethod=@"POST"; r.timeoutInterval=60;
  [r setValue:@"application/json" forHTTPHeaderField:@"Content-Type"];
  [r setValue:[@"Bearer " stringByAppendingString:tries[i][1]] forHTTPHeaderField:@"Authorization"];
  r.HTTPBody=[NSJSONSerialization dataWithJSONObject:@{@"model":ModelFor(p),@"messages":msgs} options:0 error:nil];
  void (^done)(NSData*,NSURLResponse*,NSError*)=^(NSData *d,NSURLResponse *res,NSError *e){
    id j=d.length?[NSJSONSerialization JSONObjectWithData:d options:0 error:nil]:nil;
    NSInteger code=[res isKindOfClass:[NSHTTPURLResponse class]]?[(NSHTTPURLResponse*)res statusCode]:0;
    // Replies can be any shape (Google wraps errors in an array), so check every level.
    if([j isKindOfClass:[NSArray class]]) j=[j firstObject];
    if(![j isKindOfClass:[NSDictionary class]]) j=nil;
    id choices=j[@"choices"], first=[choices isKindOfClass:[NSArray class]]?[choices firstObject]:nil;
    id message=[first isKindOfClass:[NSDictionary class]]?first[@"message"]:nil;
    id out=[message isKindOfClass:[NSDictionary class]]?message[@"content"]:nil;
    id error=j[@"error"], why=[error isKindOfClass:[NSDictionary class]]?error[@"message"]:error;
    if(![why isKindOfClass:[NSString class]]) why=e.localizedDescription?:@"No reply text.";
    if([why length]>300) why=[why substringToIndex:[why rangeOfComposedCharacterSequenceAtIndex:300].location];
    BOOL offline=e.code==NSURLErrorNotConnectedToInternet;
    dispatch_async(dispatch_get_main_queue(),^{
      if(code==200 && [out isKindOfClass:[NSString class]] && [out length]){ [D setInteger:i forKey:@"last"]; [self finish:out]; }
      else if(!offline && n+1<tries.count) [self attempt:tries index:(i+1)%tries.count count:n+1 messages:msgs];
      else { [Busy removeObjectIdenticalTo:self.chat];
        NSString *status=code?[NSString stringWithFormat:@" (HTTP %ld)",(long)code]:@"";
        [self add:@"assistant" text:[NSString stringWithFormat:@"Could not get a reply. %@%@: %@",p,status,why] error:YES]; }
    }); };
  if(NSClassFromString(@"NSURLSession")) [[[NSURLSession sharedSession] dataTaskWithRequest:r completionHandler:done] resume];
  else [NSURLConnection sendAsynchronousRequest:r queue:[NSOperationQueue new] completionHandler:^(NSURLResponse *res, NSData *data, NSError *error){ done(data,res,error); }];
}
-(void)finish:(NSString*)out{
  NSRegularExpression *x=[NSRegularExpression regularExpressionWithPattern:@"<mem>(.*?)</mem>" options:NSRegularExpressionDotMatchesLineSeparators error:nil];
  if([D boolForKey:@"memOn"]) for(NSTextCheckingResult *m in [x matchesInString:out options:0 range:NSMakeRange(0,out.length)]){
    NSString *fact=Trim([out substringWithRange:[m rangeAtIndex:1]]), *old=[D stringForKey:@"memory"]?:@"";
    if(!fact.length||[old rangeOfString:fact].location!=NSNotFound) continue;
    NSString *all=[NSString stringWithFormat:@"%@%@- %@\n",old,(old.length&&![old hasSuffix:@"\n"])?@"\n":@"",fact];
    // Drop the oldest lines so memory cannot grow without limit.
    while(all.length>4000){ NSRange line=[all rangeOfString:@"\n"]; if(line.location==NSNotFound||line.location+1>=all.length) break; all=[all substringFromIndex:line.location+1]; }
    [D setObject:all forKey:@"memory"]; }
  NSString *clean=Trim([x stringByReplacingMatchesInString:out options:0 range:NSMakeRange(0,out.length) withTemplate:@""]);
  [Busy removeObjectIdenticalTo:self.chat];
  [self add:@"assistant" text:clean.length?clean:@"Noted." error:NO];
}
@end

@interface List:UITableViewController<UIAlertViewDelegate> @end
@implementation List
-(void)viewDidLoad{ [super viewDidLoad]; self.title=@"RetroChat";
  self.navigationItem.leftBarButtonItem=[[UIBarButtonItem alloc] initWithTitle:@"Settings" style:UIBarButtonItemStylePlain target:self action:@selector(settings)];
  self.navigationItem.rightBarButtonItem=[[UIBarButtonItem alloc] initWithBarButtonSystemItem:UIBarButtonSystemItemCompose target:self action:@selector(compose)]; }
-(void)viewWillAppear:(BOOL)a{ [super viewWillAppear:a]; Theme(self.navigationController); self.tableView.backgroundColor=BG(); [self.tableView reloadData];
  UILabel *hint=nil;
  if(!Chats.count){ hint=[[UILabel alloc] initWithFrame:CGRectMake(0,0,self.view.bounds.size.width,120)]; hint.numberOfLines=0; hint.textAlignment=NSTextAlignmentCenter;
    hint.font=[UIFont systemFontOfSize:14]; hint.textColor=[UIColor grayColor]; hint.text=@"No chats yet.\nAdd an API key in Settings,\nthen tap the compose button."; }
  self.tableView.tableFooterView=hint?:[UIView new]; }
-(void)viewDidAppear:(BOOL)a{ [super viewDidAppear:a]; static BOOL checked; if(!checked&&BUILD_STAMP>0){ checked=YES;
   if(![D objectForKey:@"auto_update"]){
     UIAlertView *prompt=[[UIAlertView alloc] initWithTitle:@"Enable automatic updates?"
       message:@"RetroChat can check for new versions whenever you open the app."
       delegate:self cancelButtonTitle:@"No thanks" otherButtonTitles:@"Enable",nil];
     prompt.tag=42; [prompt show];
   } else if([D boolForKey:@"auto_update"]) [[Updater shared] check:self manual:NO];
 } }
-(void)alertView:(UIAlertView*)alert clickedButtonAtIndex:(NSInteger)index{
 if(alert.tag==42){ BOOL enabled=(index!=alert.cancelButtonIndex); [D setBool:enabled forKey:@"auto_update"];
   if(enabled) [[Updater shared] check:self manual:NO];
 }
}
-(void)settings{ [self.navigationController pushViewController:[Settings new] animated:YES]; }
-(void)open:(NSMutableDictionary*)d{ Chat *c=[Chat new]; c.chat=d; [self.navigationController pushViewController:c animated:YES]; }
-(void)compose{ NSMutableDictionary *d=[@{@"title":@"New chat",@"messages":[NSMutableArray array]} mutableCopy]; [self open:d]; }
-(NSInteger)tableView:(UITableView*)t numberOfRowsInSection:(NSInteger)s{ return Chats.count; }
-(UITableViewCell*)tableView:(UITableView*)t cellForRowAtIndexPath:(NSIndexPath*)i{ UITableViewCell *c=[UITableViewCell new];
  c.textLabel.text=Chats[i.row][@"title"]; c.textLabel.textColor=Text(); c.backgroundColor=Card(); c.accessoryType=1; return c; }
-(void)tableView:(UITableView*)t didSelectRowAtIndexPath:(NSIndexPath*)i{ [t deselectRowAtIndexPath:i animated:YES]; [self open:Chats[i.row]]; }
-(void)tableView:(UITableView*)t commitEditingStyle:(UITableViewCellEditingStyle)s forRowAtIndexPath:(NSIndexPath*)i{ [Chats removeObjectAtIndex:i.row]; Save(); [t reloadData]; [self viewWillAppear:NO]; }
@end

@interface App:UIResponder<UIApplicationDelegate>
@property (nonatomic, strong) UIWindow *window;
@end
@implementation App
-(BOOL)application:(UIApplication*)a didFinishLaunchingWithOptions:(NSDictionary*)o{
  [D registerDefaults:@{@"color":@0x007AFF,@"modelGoogle":DefaultGoogleModel(),@"modelOpenRouter":DefaultOpenRouterModel()}];
  LoadChats();
  OpenDB();
  self.window=[[UIWindow alloc] initWithFrame:[UIScreen mainScreen].bounds];
  self.window.rootViewController=[[UINavigationController alloc] initWithRootViewController:[List new]];
  [self.window makeKeyAndVisible]; return YES;
}
@end
int main(int c,char **v){ @autoreleasepool{ return UIApplicationMain(c,v,nil,@"App"); } }
