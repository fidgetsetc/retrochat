#import <UIKit/UIKit.h>
#import <sqlite3.h>
#import <sys/sysctl.h>
#define D [NSUserDefaults standardUserDefaults]
#define RGB(r,g,b) [UIColor colorWithRed:r/255. green:g/255. blue:b/255. alpha:1]
#define STYLE [D integerForKey:@"style"]
#define DARK [D boolForKey:@"dark"]
#define FREE [D boolForKey:@"free"]

static NSArray *Providers(void){ return FREE?@[@"Google",@"OpenRouter"]:@[@"Google",@"OpenRouter",@"OpenAI",@"Anthropic",@"Groq",@"Mistral",@"Custom"]; }
static NSString *URLFor(NSString *p){
  if([p isEqual:@"Custom"]) return [D stringForKey:@"customURL"]?:@"";
  return @{@"Google":@"https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
   @"OpenRouter":@"https://openrouter.ai/api/v1/chat/completions",@"OpenAI":@"https://api.openai.com/v1/chat/completions",
   @"Anthropic":@"https://api.anthropic.com/v1/chat/completions",@"Groq":@"https://api.groq.com/openai/v1/chat/completions",
   @"Mistral":@"https://api.mistral.ai/v1/chat/completions"}[p];
}
static NSString *K(NSString *a,NSString *p){ return [a stringByAppendingString:p]; }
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
  b.barTintColor=STYLE==2?Accent():(DARK?RGB(35,35,40):nil);
  b.tintColor=flat?Accent():on;
  if(STYLE==0) [b setBackgroundImage:[Gloss(DARK?RGB(45,45,52):Accent(),64,0) resizableImageWithCapInsets:UIEdgeInsetsZero] forBarMetrics:UIBarMetricsDefault];
  b.titleTextAttributes=@{NSForegroundColorAttributeName:flat?Text():on};
  b.layer.shadowOpacity=STYLE==2?.4:0; b.layer.shadowOffset=CGSizeMake(0,2);
}

static NSMutableArray *Chats;
static NSString *ChatsPath(void){ return [NSHomeDirectory() stringByAppendingPathComponent:@"Documents/chats.plist"]; }
static void Save(void){ [Chats writeToFile:ChatsPath() atomically:YES]; }
static sqlite3 *DB;
static void Run(NSString *sql,NSString *arg){ sqlite3_stmt *q;
  if(sqlite3_prepare_v2(DB,sql.UTF8String,-1,&q,NULL)!=SQLITE_OK) return;
  if(arg) sqlite3_bind_text(q,1,arg.UTF8String,-1,SQLITE_TRANSIENT);
  sqlite3_step(q); sqlite3_finalize(q); }
static NSArray *Notes(void){ NSMutableArray *a=[NSMutableArray array]; sqlite3_stmt *q;
  if(sqlite3_prepare_v2(DB,"SELECT id,text FROM notes ORDER BY id",-1,&q,NULL)!=SQLITE_OK) return a;
  while(sqlite3_step(q)==SQLITE_ROW) [a addObject:@[@(sqlite3_column_int64(q,0)),[NSString stringWithUTF8String:(const char*)sqlite3_column_text(q,1)]?:@""]];
  sqlite3_finalize(q); return a; }
static void OpenDB(void){
  NSString *path=[NSHomeDirectory() stringByAppendingPathComponent:@"Documents/knowledge.db"];
  sqlite3_open(path.UTF8String,&DB);
  Run(@"CREATE TABLE IF NOT EXISTS notes(id INTEGER PRIMARY KEY,text TEXT)",nil);
  if([D integerForKey:@"seed"]>=3) return;
    Run(@"DELETE FROM notes WHERE text=?",@"iPhone 4s: released October 2011, Apple A5 chip, 512 MB RAM, 3.5-inch 960x640 screen, 30-pin connector, 8 MP camera, introduced Siri. iOS 9 is its last major version.");
    Run(@"DELETE FROM notes WHERE text=?",@"On iOS 9, many current apps and websites fail because they need newer iOS versions or newer security certificates.");
    Run(@"DELETE FROM notes WHERE text=?",@"Restart an iPhone 4s: hold Sleep/Wake and slide to power off. Force restart: hold Sleep/Wake and Home until the Apple logo.");
    Run(@"DELETE FROM notes WHERE text=?",@"DFU mode on iPhone 4s: connected to a computer, hold Sleep/Wake and Home about 10 seconds, release Sleep/Wake, keep holding Home until the computer detects it. The screen stays black.");
  NSString *seed=[NSString stringWithContentsOfFile:[[NSBundle mainBundle] pathForResource:@"knowledge" ofType:@"txt"] encoding:NSUTF8StringEncoding error:nil];
  for(NSString *l in [seed componentsSeparatedByString:@"\n"]) if(l.length) Run(@"INSERT INTO notes(text) SELECT ?1 WHERE NOT EXISTS(SELECT 1 FROM notes WHERE text=?1)",l);
  [D setInteger:3 forKey:@"seed"]; }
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
-(void)viewDidLoad{ [super viewDidLoad]; self.edgesForExtendedLayout=0;
  tv=[[UITextView alloc] initWithFrame:self.view.bounds]; tv.autoresizingMask=18; tv.font=[UIFont systemFontOfSize:15];
  tv.backgroundColor=Card(); tv.textColor=Text(); tv.autocorrectionType=UITextAutocorrectionTypeNo; tv.autocapitalizationType=0;
  tv.text=[D stringForKey:self.key]; [self.view addSubview:tv];
  tv.contentInset=UIEdgeInsetsMake(0,0,216,0); }
-(void)viewWillDisappear:(BOOL)a{ [D setObject:tv.text forKey:self.key]; }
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
-(void)viewDidLoad{ [super viewDidLoad]; self.title=@"Accent colour"; self.edgesForExtendedLayout=0; self.view.backgroundColor=BG();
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

@interface Settings:UITableViewController @end
@implementation Settings { NSArray *rows; }
-(instancetype)init{ self=[super initWithStyle:UITableViewStyleGrouped]; self.title=@"Settings"; return self; }
-(void)reload{
  NSMutableArray *keys=[NSMutableArray array], *models=[NSMutableArray array];
  for(NSString *p in Providers()){ [keys addObject:@[K(p,@" API keys (one per line)"),@"edit",K(@"keys",p)]]; [models addObject:@[K(p,@" model"),@"edit",K(@"model",p)]]; }
  if(!FREE) [models addObject:@[@"Custom endpoint URL",@"edit",@"customURL"]];
  rows=@[@[@[@"Free mode",@"switch",@"free"],@[@"Theme",@"theme",@""],@[@"Accent colour",@"color",@""]],
    keys,models,@[@[@"Remember things about me",@"switch",@"memOn"],@[@"View / edit memory",@"edit",@"memory"],@[@"Custom instructions",@"edit",@"system"],
    @[@"Local knowledge",@"notes",@""],@[@"Share device info with AI",@"switch",@"devInfo"]]];
  Theme(self.navigationController); self.tableView.backgroundView=nil; self.tableView.backgroundColor=BG(); [self.tableView reloadData];
}
-(void)viewWillAppear:(BOOL)a{ [super viewWillAppear:a]; [self reload]; }
-(NSInteger)numberOfSectionsInTableView:(UITableView*)t{ return rows.count; }
-(NSInteger)tableView:(UITableView*)t numberOfRowsInSection:(NSInteger)s{ return [rows[s] count]; }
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
  if([k isEqual:@"free"]&&s.on){ [D setObject:@"gemini-3-flash-preview" forKey:@"modelGoogle"]; [D setObject:@"openrouter/free" forKey:@"modelOpenRouter"]; }
  [self reload]; }
-(void)tableView:(UITableView*)t didSelectRowAtIndexPath:(NSIndexPath*)i{
  NSArray *r=rows[i.section][i.row]; [t deselectRowAtIndexPath:i animated:YES];
  if([r[1] isEqual:@"theme"]) [self.navigationController pushViewController:[ThemeList new] animated:YES];
  else if([r[1] isEqual:@"color"]) [self.navigationController pushViewController:[ColorPicker new] animated:YES];
  else if([r[1] isEqual:@"edit"]){ Editor *e=[Editor new]; e.key=r[2]; e.title=r[0]; [self.navigationController pushViewController:e animated:YES]; }
  else if([r[1] isEqual:@"notes"]){ NotesList *v=[NotesList new]; v.title=r[0]; [self.navigationController pushViewController:v animated:YES]; }
}
@end

@interface Chat:UIViewController<UITableViewDataSource,UITableViewDelegate>
@property NSMutableDictionary *chat;
@end
@implementation Chat { UITableView *table; UITextField *field; UIButton *send; UIView *bar; CGFloat kb; BOOL busy; }
-(void)viewDidLoad{ [super viewDidLoad]; self.edgesForExtendedLayout=0; self.title=@"Chat";
  table=[UITableView new]; table.dataSource=self; table.delegate=self; table.separatorStyle=0; table.backgroundColor=BG(); table.keyboardDismissMode=UIScrollViewKeyboardDismissModeOnDrag;
  bar=[UIView new]; bar.backgroundColor=Card();
  field=[UITextField new]; field.borderStyle=UITextBorderStyleRoundedRect; field.placeholder=@"Message"; field.textColor=[UIColor blackColor];
  send=[UIButton buttonWithType:UIButtonTypeCustom]; [send setTitle:@"Send" forState:0]; [send setTitleColor:On() forState:0];
  [send setBackgroundImage:[Gloss(Accent(),32,STYLE==2?2:8) resizableImageWithCapInsets:UIEdgeInsetsMake(0,8,0,8)] forState:0];
  if(STYLE!=0){ [send setBackgroundImage:nil forState:0]; send.backgroundColor=STYLE==2?Accent():nil; [send setTitleColor:STYLE==1?Accent():On() forState:0]; send.layer.cornerRadius=STYLE==2?16:0; }
  [send addTarget:self action:@selector(send) forControlEvents:UIControlEventTouchUpInside];
  [bar addSubview:field]; [bar addSubview:send]; [self.view addSubview:table]; [self.view addSubview:bar];
  [[NSNotificationCenter defaultCenter] addObserver:self selector:@selector(keyboard:) name:UIKeyboardWillChangeFrameNotification object:nil];
}
-(void)viewDidLayoutSubviews{ CGFloat w=self.view.bounds.size.width, h=self.view.bounds.size.height-kb;
  table.frame=CGRectMake(0,0,w,h-44); bar.frame=CGRectMake(0,h-44,w,44); field.frame=CGRectMake(8,7,w-84,30); send.frame=CGRectMake(w-68,6,60,32); }
-(void)keyboard:(NSNotification*)n{ CGRect f=[n.userInfo[UIKeyboardFrameEndUserInfoKey] CGRectValue];
  kb=MAX(0,[UIScreen mainScreen].bounds.size.height-f.origin.y); [self.view setNeedsLayout]; [self.view layoutIfNeeded]; [self refresh]; }
-(void)refresh{ [table reloadData]; NSInteger n=[self.chat[@"messages"] count];
  if(n) [table scrollToRowAtIndexPath:[NSIndexPath indexPathForRow:n-1 inSection:0] atScrollPosition:UITableViewScrollPositionBottom animated:NO]; }
-(NSInteger)tableView:(UITableView*)t numberOfRowsInSection:(NSInteger)s{ return [self.chat[@"messages"] count]; }
-(CGSize)sizeFor:(NSString*)s{ return [s boundingRectWithSize:CGSizeMake(230,CGFLOAT_MAX) options:NSStringDrawingUsesLineFragmentOrigin attributes:@{NSFontAttributeName:[UIFont systemFontOfSize:15]} context:nil].size; }
-(CGFloat)tableView:(UITableView*)t heightForRowAtIndexPath:(NSIndexPath*)i{ return ceil([self sizeFor:self.chat[@"messages"][i.row][@"content"]].height)+28; }
-(UITableViewCell*)tableView:(UITableView*)t cellForRowAtIndexPath:(NSIndexPath*)i{
  NSDictionary *m=self.chat[@"messages"][i.row]; BOOL me=[m[@"role"] isEqual:@"user"]; CGSize z=[self sizeFor:m[@"content"]];
  UITableViewCell *c=[UITableViewCell new]; c.backgroundColor=[UIColor clearColor]; c.selectionStyle=0;
  CGFloat w=ceil(z.width)+24, x=me?t.bounds.size.width-w-8:8, rad=STYLE==2?2:16;
  UIView *b=[[UIView alloc] initWithFrame:CGRectMake(x,4,w,ceil(z.height)+20)]; UIColor *col=me?Accent():Card();
  b.backgroundColor=col; b.layer.cornerRadius=rad;
  if(STYLE==0){ UIImageView *g=[[UIImageView alloc] initWithImage:[Gloss(col,b.frame.size.height,16) resizableImageWithCapInsets:UIEdgeInsetsMake(0,16,0,16)]]; g.frame=b.bounds; b.backgroundColor=nil; [b addSubview:g]; }
  if(STYLE!=1){ b.layer.shadowOpacity=.3; b.layer.shadowRadius=1; b.layer.shadowOffset=CGSizeMake(0,1); }
  else if(!me&&!DARK) b.backgroundColor=RGB(229,229,234);
  UILabel *l=[[UILabel alloc] initWithFrame:CGRectMake(12,10,ceil(z.width),ceil(z.height))]; l.numberOfLines=0; l.font=[UIFont systemFontOfSize:15]; l.text=m[@"content"]; l.textColor=me?On():Text();
  [b addSubview:l]; [c.contentView addSubview:b]; return c;
}
-(void)tableView:(UITableView*)t didSelectRowAtIndexPath:(NSIndexPath*)i{ [UIPasteboard generalPasteboard].string=self.chat[@"messages"][i.row][@"content"]; }
-(void)add:(NSString*)role text:(NSString*)s{ [self.chat[@"messages"] addObject:@{@"role":role,@"content":s}]; Save(); [self refresh]; }
-(void)send{
  NSString *s=[field.text stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]]; if(busy||!s.length) return;
  field.text=@""; if(![self.chat[@"messages"] count]) self.chat[@"title"]=s; [self add:@"user" text:s];
  NSMutableArray *tries=[NSMutableArray array];
  for(NSString *p in Providers()) for(NSString *k in [[D stringForKey:K(@"keys",p)] componentsSeparatedByCharactersInSet:[NSCharacterSet whitespaceAndNewlineCharacterSet]]) if(k.length) [tries addObject:@[p,k]];
  if(!tries.count){ [self add:@"assistant" text:@"Add an API key in Settings first."]; return; }
  NSMutableString *sys=[NSMutableString stringWithFormat:@"You are a helpful assistant. Today is %@.\n%@\nReference notes:\n%@",[NSDate date],[D stringForKey:@"system"]?:@"",Knowledge()];
  if([D boolForKey:@"memOn"]) [sys appendFormat:@"\nKnown about the user:\n%@\nIf the user shares a new lasting fact about themselves, end with <mem>the fact</mem>. Never store passwords or keys.",[D stringForKey:@"memory"]?:@""];
  [sys appendFormat:@"\n%@",DeviceNote()];
  NSArray *all=self.chat[@"messages"]; NSUInteger n=MIN(all.count,20);
  NSMutableArray *msgs=[NSMutableArray arrayWithObject:@{@"role":@"system",@"content":sys}];
  [msgs addObjectsFromArray:[all subarrayWithRange:NSMakeRange(all.count-n,n)]];
  busy=YES; self.title=@"Thinking…"; [self attempt:tries index:[D integerForKey:@"last"]%tries.count count:0 messages:msgs];
}
-(void)attempt:(NSArray*)tries index:(NSUInteger)i count:(NSUInteger)n messages:(NSArray*)msgs{
  NSString *p=tries[i][0], *model=[D stringForKey:K(@"model",p)];
  NSMutableURLRequest *r=[NSMutableURLRequest requestWithURL:[NSURL URLWithString:URLFor(p)]?:[NSURL URLWithString:@"https://invalid.invalid"]];
  r.HTTPMethod=@"POST"; r.timeoutInterval=60;
  [r setValue:@"application/json" forHTTPHeaderField:@"Content-Type"];
  [r setValue:[@"Bearer " stringByAppendingString:tries[i][1]] forHTTPHeaderField:@"Authorization"];
  r.HTTPBody=[NSJSONSerialization dataWithJSONObject:@{@"model":model?:@"",@"messages":msgs} options:0 error:nil];
  [[[NSURLSession sharedSession] dataTaskWithRequest:r completionHandler:^(NSData *d,NSURLResponse *res,NSError *e){
    id j=d?[NSJSONSerialization JSONObjectWithData:d options:0 error:nil]:nil; NSInteger code=[(NSHTTPURLResponse*)res statusCode];
    NSString *out=nil; @try{ out=j[@"choices"][0][@"message"][@"content"]; }@catch(id x){}
    dispatch_async(dispatch_get_main_queue(),^{
      if(code==200 && [out isKindOfClass:[NSString class]]){ [D setInteger:i forKey:@"last"]; [self finish:out]; }
      else if(n+1<tries.count) [self attempt:tries index:(i+1)%tries.count count:n+1 messages:msgs];
      else [self finish:[NSString stringWithFormat:@"All keys failed. Last: %@ HTTP %ld %@",p,(long)code,e.localizedDescription?:[[NSString alloc] initWithData:d?:[NSData data] encoding:NSUTF8StringEncoding]]];
    }); }] resume];
}
-(void)finish:(NSString*)out{
  NSRegularExpression *x=[NSRegularExpression regularExpressionWithPattern:@"<mem>(.*?)</mem>" options:NSRegularExpressionDotMatchesLineSeparators error:nil];
  if([D boolForKey:@"memOn"]) for(NSTextCheckingResult *m in [x matchesInString:out options:0 range:NSMakeRange(0,out.length)])
    [D setObject:[NSString stringWithFormat:@"%@- %@\n",[D stringForKey:@"memory"]?:@"",[out substringWithRange:[m rangeAtIndex:1]]] forKey:@"memory"];
  busy=NO; self.title=@"Chat";
  [self add:@"assistant" text:[x stringByReplacingMatchesInString:out options:0 range:NSMakeRange(0,out.length) withTemplate:@""]];
}
@end

@interface List:UITableViewController @end
@implementation List
-(void)viewDidLoad{ [super viewDidLoad]; self.title=@"RetroChat";
  self.navigationItem.leftBarButtonItem=[[UIBarButtonItem alloc] initWithTitle:@"Settings" style:UIBarButtonItemStylePlain target:self action:@selector(settings)];
  self.navigationItem.rightBarButtonItem=[[UIBarButtonItem alloc] initWithBarButtonSystemItem:UIBarButtonSystemItemCompose target:self action:@selector(compose)]; }
-(void)viewWillAppear:(BOOL)a{ [super viewWillAppear:a]; Theme(self.navigationController); self.tableView.backgroundColor=BG(); [self.tableView reloadData]; }
-(void)settings{ [self.navigationController pushViewController:[Settings new] animated:YES]; }
-(void)open:(NSMutableDictionary*)d{ Chat *c=[Chat new]; c.chat=d; [self.navigationController pushViewController:c animated:YES]; }
-(void)compose{ NSMutableDictionary *d=[@{@"title":@"New chat",@"messages":[NSMutableArray array]} mutableCopy]; [Chats insertObject:d atIndex:0]; [self open:d]; }
-(NSInteger)tableView:(UITableView*)t numberOfRowsInSection:(NSInteger)s{ return Chats.count; }
-(UITableViewCell*)tableView:(UITableView*)t cellForRowAtIndexPath:(NSIndexPath*)i{ UITableViewCell *c=[UITableViewCell new];
  c.textLabel.text=Chats[i.row][@"title"]; c.textLabel.textColor=Text(); c.backgroundColor=Card(); c.accessoryType=1; return c; }
-(void)tableView:(UITableView*)t didSelectRowAtIndexPath:(NSIndexPath*)i{ [t deselectRowAtIndexPath:i animated:YES]; [self open:Chats[i.row]]; }
-(void)tableView:(UITableView*)t commitEditingStyle:(UITableViewCellEditingStyle)s forRowAtIndexPath:(NSIndexPath*)i{ [Chats removeObjectAtIndex:i.row]; Save(); [t reloadData]; }
@end

@interface App:UIResponder<UIApplicationDelegate>
@property (nonatomic, strong) UIWindow *window;
@end
@implementation App
-(BOOL)application:(UIApplication*)a didFinishLaunchingWithOptions:(NSDictionary*)o{
  [D registerDefaults:@{@"color":@0x007AFF,@"modelGoogle":@"gemini-3-flash-preview",@"modelOpenRouter":@"openrouter/free"}];
  Chats=(__bridge_transfer NSMutableArray*)CFPropertyListCreateDeepCopy(NULL,(__bridge CFPropertyListRef)([NSArray arrayWithContentsOfFile:ChatsPath()]?:@[]),kCFPropertyListMutableContainers);
  OpenDB();
  self.window=[[UIWindow alloc] initWithFrame:[UIScreen mainScreen].bounds];
  self.window.rootViewController=[[UINavigationController alloc] initWithRootViewController:[List new]];
  [self.window makeKeyAndVisible]; return YES;
}
@end
int main(int c,char **v){ @autoreleasepool{ return UIApplicationMain(c,v,nil,@"App"); } }
